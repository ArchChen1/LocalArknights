package com.hypergryph.arknights;

import com.alibaba.fastjson.JSONObject;
import com.hypergryph.arknights.core.dao.userDao;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * 多端互踢：校验游戏服请求头里的 secret。
 *
 * <p>官服行为（抓包实测）：旧端被新登录顶掉后，下一次任意游戏服请求返回
 * HTTP 401 + {@code {"statusCode":401,"error":"Unauthorized","message":"invalid session"}}
 * （响应头 {@code seqnum: null}），客户端收到后自动调 /user/online/v1/loginout 并退回登录界面。
 *
 * <p>只有 game 包的接口会带 secret 请求头，/account/login 等不带 secret 的不受影响。
 */
@Component
public class SessionInterceptor implements HandlerInterceptor {

    private static final Logger LOGGER = LoggerFactory.getLogger(SessionInterceptor.class);

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String secret = request.getHeader("secret");
        if (secret == null || secret.isEmpty()) {
            return true;
        }
        if (request.getRequestURI().startsWith("/admin")) {
            return true;
        }
        // 客户端可能仍带着上次缓存的旧 secret 头来调 /account/login（身份由 body 里的 token 决定），不能拦
        if ("/account/login".equals(request.getRequestURI())) {
            return true;
        }
        if (userDao.queryAccountBySecret(secret).size() == 1) {
            return true;
        }
        LOGGER.info("[session] 失效 secret 请求 {} -> 401 invalid session", request.getRequestURI());
        response.setStatus(401);
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json; charset=utf-8");
        response.setHeader("seqnum", "null");
        JSONObject body = new JSONObject(true);
        body.put("statusCode", 401);
        body.put("error", "Unauthorized");
        body.put("message", "invalid session");
        response.getWriter().write(body.toJSONString());
        return false;
    }
}