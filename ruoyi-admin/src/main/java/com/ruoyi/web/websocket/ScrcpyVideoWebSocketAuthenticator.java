package com.ruoyi.web.websocket;

import com.ruoyi.common.constant.Constants;
import com.ruoyi.common.core.domain.model.LoginUser;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.framework.web.service.TokenService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * WebSocket 连接鉴权，复用项目现有的 TokenService(Redis + JWT) 认证机制。
 *
 * <p>浏览器 WebSocket API 无法自定义请求头，因此握手时通过 URL 参数 token 传递令牌，
 * 由 TokenService 从 Redis 中解析登录用户，并按现有权限模型校验访问权限。</p>
 *
 * @author ruoyi
 */
@Component
public class ScrcpyVideoWebSocketAuthenticator
{
    /** 查看视频流所需权限，与 ScrcpyVideoController 保持一致 */
    public static final String VIEW_PERMISSION = "monitor:scrcpy:list";

    @Autowired
    private TokenService tokenService;

    /**
     * 根据令牌解析登录用户，令牌无效或已过期返回 null。
     */
    public LoginUser authenticate(String token)
    {
        if (StringUtils.isEmpty(token))
        {
            return null;
        }
        String value = token.startsWith(Constants.TOKEN_PREFIX)
                ? token.substring(Constants.TOKEN_PREFIX.length())
                : token;
        return tokenService.getLoginUserByToken(value);
    }

    /**
     * 校验登录用户是否具备指定权限。
     */
    public boolean hasPermission(LoginUser loginUser, String permission)
    {
        if (loginUser == null || StringUtils.isEmpty(permission))
        {
            return false;
        }
        Set<String> permissions = loginUser.getPermissions();
        return permissions != null
                && (permissions.contains(Constants.ALL_PERMISSION) || permissions.contains(permission));
    }
}
