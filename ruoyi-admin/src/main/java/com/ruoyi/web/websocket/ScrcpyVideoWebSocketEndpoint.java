package com.ruoyi.web.websocket;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.ruoyi.common.core.domain.model.LoginUser;
import com.ruoyi.system.device.scrcpy.config.ScrcpyProperties;
import com.ruoyi.system.device.scrcpy.video.ws.ScrcpyVideoClientConnection;
import com.ruoyi.system.device.scrcpy.video.ws.ScrcpyVideoStreamHub;
import com.ruoyi.system.device.scrcpy.video.ws.ScrcpyVideoWebSocketProtocol;
import com.ruoyi.system.service.IMonitorDeviceService;
import jakarta.websocket.CloseReason;
import jakarta.websocket.Endpoint;
import jakarta.websocket.EndpointConfig;
import jakarta.websocket.MessageHandler;
import jakarta.websocket.Session;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * scrcpy 实时视频 WebSocket 端点，地址：/ws/scrcpy/video?token=xxx
 *
 * <p>端点本身无状态，每个浏览器连接的状态保存在 jakarta.websocket Session 的
 * userProperties 中，因此单例 Bean 可同时服务多个客户端。</p>
 *
 * @author ruoyi
 */
@Component
public class ScrcpyVideoWebSocketEndpoint extends Endpoint
{
    private static final Logger log = LoggerFactory.getLogger(ScrcpyVideoWebSocketEndpoint.class);

    /** Session userProperties 中保存客户端连接的 key */
    private static final String CLIENT_PROPERTY = "scrcpyVideoClient";

    private static final String TYPE_SUBSCRIBE = "subscribe";

    private static final String TYPE_UNSUBSCRIBE = "unsubscribe";

    private static final String TYPE_PING = "ping";

    @Autowired
    private ScrcpyVideoStreamHub streamHub;

    @Autowired
    private ScrcpyVideoWebSocketAuthenticator authenticator;

    @Autowired
    private IMonitorDeviceService monitorDeviceService;

    @Autowired
    private ScrcpyProperties scrcpyProperties;

    @Override
    public void onOpen(Session session, EndpointConfig config)
    {
        session.setMaxIdleTimeout(scrcpyProperties.getWsMaxIdleTimeout());
        LoginUser loginUser = authenticator.authenticate(firstParameter(session, "token"));
        if (loginUser == null)
        {
            reject(session, "AUTH_FAILED", "令牌无效或已过期");
            return;
        }
        if (!authenticator.hasPermission(loginUser, ScrcpyVideoWebSocketAuthenticator.VIEW_PERMISSION))
        {
            reject(session, "PERMISSION_DENIED", "无视频查看权限");
            return;
        }
        ScrcpyVideoClientConnection client = streamHub.registerClient(new JakartaScrcpyVideoSink(session));
        session.getUserProperties().put(CLIENT_PROPERTY, client);
        client.offerText(ScrcpyVideoWebSocketProtocol.readyMessage(client.getClientId(),
                scrcpyProperties.getWsHeartbeatInterval(), scrcpyProperties.getWsMaxSubscriptionsPerClient()));
        session.addMessageHandler(String.class, new MessageHandler.Whole<String>()
        {
            @Override
            public void onMessage(String message)
            {
                handleTextMessage(client, loginUser, message);
            }
        });
        log.info("scrcpy 视频 WebSocket 已连接, client={}, user={}", client.getClientId(), loginUser.getUsername());
    }

    @Override
    public void onClose(Session session, CloseReason closeReason)
    {
        removeClient(session);
        log.info("scrcpy 视频 WebSocket 已断开, client={}, code={}", session.getId(), closeReason.getCloseCode());
    }

    @Override
    public void onError(Session session, Throwable thr)
    {
        removeClient(session);
        log.warn("scrcpy 视频 WebSocket 异常, client={}, error={}", session.getId(), thr.getMessage());
    }

    private void handleTextMessage(ScrcpyVideoClientConnection client, LoginUser loginUser, String payload)
    {
        if (client.isClosed())
        {
            return;
        }
        JSONObject json;
        try
        {
            json = JSON.parseObject(payload);
        }
        catch (RuntimeException e)
        {
            client.offerText(ScrcpyVideoWebSocketProtocol.errorMessage(null, "BAD_MESSAGE", "消息不是合法 JSON"));
            return;
        }
        if (json == null)
        {
            client.offerText(ScrcpyVideoWebSocketProtocol.errorMessage(null, "BAD_MESSAGE", "消息不能为空"));
            return;
        }
        String type = json.getString("type");
        if (type == null)
        {
            client.offerText(ScrcpyVideoWebSocketProtocol.errorMessage(null, "BAD_MESSAGE", "缺少消息类型 type"));
            return;
        }
        switch (type)
        {
            case TYPE_SUBSCRIBE:
                handleSubscribe(client, loginUser, json);
                break;
            case TYPE_UNSUBSCRIBE:
                handleUnsubscribe(client, json);
                break;
            case TYPE_PING:
                client.offerText(ScrcpyVideoWebSocketProtocol.pongMessage());
                break;
            default:
                client.offerText(ScrcpyVideoWebSocketProtocol.errorMessage(null, "UNSUPPORTED_TYPE",
                        "不支持的消息类型: " + type));
        }
    }

    private void handleSubscribe(ScrcpyVideoClientConnection client, LoginUser loginUser, JSONObject json)
    {
        String serial = json.getString("serial");
        if (serial == null || serial.isBlank())
        {
            client.offerText(ScrcpyVideoWebSocketProtocol.errorMessage(null, "SUBSCRIPTION_INVALID",
                    "serial 不能为空"));
            return;
        }
        if (serial.getBytes(StandardCharsets.UTF_8).length > ScrcpyVideoWebSocketProtocol.MAX_SERIAL_BYTES)
        {
            client.offerText(ScrcpyVideoWebSocketProtocol.errorMessage(null, "SUBSCRIPTION_INVALID",
                    "serial 长度超出限制"));
            return;
        }
        if (!authenticator.hasPermission(loginUser, ScrcpyVideoWebSocketAuthenticator.VIEW_PERMISSION))
        {
            client.offerText(ScrcpyVideoWebSocketProtocol.errorMessage(serial, "SUBSCRIPTION_DENIED",
                    "无该设备的视频查看权限"));
            return;
        }
        boolean online;
        try
        {
            online = monitorDeviceService.isOnline(serial);
        }
        catch (RuntimeException e)
        {
            client.offerText(ScrcpyVideoWebSocketProtocol.errorMessage(serial, "DEVICE_INVALID",
                    "设备不存在或 serial 非法"));
            return;
        }
        if (!online)
        {
            client.offerText(ScrcpyVideoWebSocketProtocol.errorMessage(serial, "DEVICE_OFFLINE",
                    "设备不在线: " + serial));
            return;
        }
        int maxSubscriptions = Math.max(1, scrcpyProperties.getWsMaxSubscriptionsPerClient());
        if (!client.hasSubscription(serial) && client.subscriptionCount() >= maxSubscriptions)
        {
            client.offerText(ScrcpyVideoWebSocketProtocol.errorMessage(serial, "SUBSCRIPTION_LIMIT",
                    "单个客户端最多订阅 " + maxSubscriptions + " 台设备"));
            return;
        }
        client.offerText(ScrcpyVideoWebSocketProtocol.subscribedMessage(serial));
        streamHub.subscribe(client, serial);
    }

    private void handleUnsubscribe(ScrcpyVideoClientConnection client, JSONObject json)
    {
        String serial = json.getString("serial");
        if (serial == null || serial.isBlank())
        {
            client.offerText(ScrcpyVideoWebSocketProtocol.errorMessage(null, "SUBSCRIPTION_INVALID",
                    "serial 不能为空"));
            return;
        }
        streamHub.unsubscribe(client, serial);
        client.offerText(ScrcpyVideoWebSocketProtocol.unsubscribedMessage(serial));
    }

    private void removeClient(Session session)
    {
        Object value = session.getUserProperties().get(CLIENT_PROPERTY);
        if (value instanceof ScrcpyVideoClientConnection client)
        {
            streamHub.removeClient(client.getClientId());
        }
    }

    /**
     * 鉴权失败时发送错误消息并按策略关闭连接，握手阶段不推送任何视频数据。
     */
    private void reject(Session session, String code, String message)
    {
        try
        {
            if (session.isOpen())
            {
                session.getBasicRemote().sendText(ScrcpyVideoWebSocketProtocol.errorMessage(null, code, message));
                session.close(new CloseReason(CloseReason.CloseCodes.VIOLATED_POLICY, message));
            }
        }
        catch (IOException e)
        {
            log.debug("关闭未通过鉴权的 WebSocket 连接失败, client={}, error={}", session.getId(), e.getMessage());
        }
    }

    private String firstParameter(Session session, String name)
    {
        Map<String, List<String>> parameters = session.getRequestParameterMap();
        List<String> values = parameters == null ? null : parameters.get(name);
        if (values == null || values.isEmpty())
        {
            return null;
        }
        return values.get(0);
    }
}
