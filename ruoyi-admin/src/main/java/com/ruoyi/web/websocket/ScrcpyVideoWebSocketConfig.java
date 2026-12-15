package com.ruoyi.web.websocket;

import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.websocket.DeploymentException;
import jakarta.websocket.server.ServerContainer;
import jakarta.websocket.server.ServerEndpointConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.web.servlet.ServletListenerRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * scrcpy 视频 WebSocket 端点注册配置。
 *
 * <p>项目未引入 spring-websocket，仅依赖 spring-boot-starter-web 传递的
 * tomcat-embed-websocket。该 jar 的 WsSci 会在 ServletContext 初始化阶段创建
 * jakarta.websocket ServerContainer。</p>
 *
 * <p>注意：Spring Boot 的 ServletContextInitializer 与 WsSci 同为
 * ServletContainerInitializer，顺序无法保证(实测 Initializer 先执行，此时
 * ServerContainer 尚未创建)。因此这里改用 ServletContextListener，
 * 监听器必然在全部 ServletContainerInitializer 之后执行，可以稳定拿到
 * ServerContainer。该方案不新增 Maven 依赖，也不改动原有 Web 架构。</p>
 *
 * @author ruoyi
 */
@Configuration
public class ScrcpyVideoWebSocketConfig
{
    private static final Logger log = LoggerFactory.getLogger(ScrcpyVideoWebSocketConfig.class);

    /** WebSocket 端点地址 */
    public static final String ENDPOINT_PATH = "/ws/scrcpy/video";

    /** Tomcat WsSci 写入 ServletContext 的 ServerContainer 属性名 */
    private static final String SERVER_CONTAINER_ATTRIBUTE = "jakarta.websocket.server.ServerContainer";

    @Bean
    public ServletListenerRegistrationBean<ServletContextListener> scrcpyVideoWebSocketListener(
            ScrcpyVideoWebSocketEndpoint endpoint)
    {
        return new ServletListenerRegistrationBean<>(new ServletContextListener()
        {
            @Override
            public void contextInitialized(ServletContextEvent event)
            {
                registerEndpoint(event.getServletContext(), endpoint);
            }
        });
    }

    private void registerEndpoint(ServletContext servletContext, ScrcpyVideoWebSocketEndpoint endpoint)
    {
        Object attribute = servletContext.getAttribute(SERVER_CONTAINER_ATTRIBUTE);
        if (!(attribute instanceof ServerContainer container))
        {
            log.error("未找到 jakarta.websocket ServerContainer, scrcpy 视频 WebSocket 端点注册失败");
            return;
        }
        ServerEndpointConfig endpointConfig = ServerEndpointConfig.Builder
                .create(ScrcpyVideoWebSocketEndpoint.class, ENDPOINT_PATH)
                .configurator(new ServerEndpointConfig.Configurator()
                {
                    @Override
                    public <T> T getEndpointInstance(Class<T> clazz) throws InstantiationException
                    {
                        return clazz.cast(endpoint);
                    }
                })
                .build();
        try
        {
            container.addEndpoint(endpointConfig);
            log.info("scrcpy 视频 WebSocket 端点已注册: {}", ENDPOINT_PATH);
        }
        catch (DeploymentException e)
        {
            throw new IllegalStateException("注册 scrcpy 视频 WebSocket 端点失败", e);
        }
    }
}
