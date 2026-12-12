/**
 * APIリクエストのレート制限を担当するインターセプター
 *
 * @RestController または @ResponseBody が付いたハンドラーを自動判定し、
 * IPアドレス単位で秒間・分間のリクエスト回数を制限する。
 * 通常の画面遷移と、明示的に除外したエンドポイントは制限対象外とする。
 *
 * 制限回数はインスタンス内のメモリで管理するため、
 * 複数インスタンス間では共有されない。
 */
package com.app.myblogpusher.interceptor;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import com.app.myblogpusher.service.ApplicationErrorLogService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class ApiRateLimitInterceptor implements HandlerInterceptor {

	private static final long MIN_REQUEST_INTERVAL_MILLIS = 250L;
	private static final long MINUTE_LIMIT_MILLIS = 60_000L;
	private static final int MAX_REQUESTS_PER_MINUTE = 120;

	/**
	 * レート制限を適用しないエンドポイント
	 *
	 * ヘルスチェックと、画面表示時に自動取得する記事リンク用APIを除外する。
	 */
	private static final Set<String> EXCLUDED_PATHS = Set.of(
			"/health",
			"/article/link/articles",
			"/article/link/categories",
			"/template/api/layout/cell/save",
			"/template/api/save");

	/**
	 * エラー記録サービス
	 */
	private final ApplicationErrorLogService applicationErrorLogService;

	/**
	 * IPアドレスごとのリクエスト履歴
	 */
	private final ConcurrentMap<String, RequestHistory> requestHistories = new ConcurrentHashMap<>();

	public ApiRateLimitInterceptor(
			ApplicationErrorLogService applicationErrorLogService) {
		this.applicationErrorLogService = applicationErrorLogService;
	}

	/**
	 * APIリクエストを判定し、制限超過時はHTTP 429を返す。
	 */
	@Override
	public boolean preHandle(
			HttpServletRequest request,
			HttpServletResponse response,
			Object handler) throws IOException {

		if (!(handler instanceof HandlerMethod handlerMethod)) {
			System.out.println(
					"[ApiRateLimit] SKIP non-HandlerMethod"
							+ " method=" + request.getMethod()
							+ " uri=" + request.getRequestURI());
			return true;
		}

		String path = getRequestPath(request);

		if (!isApiHandler(handlerMethod)) {
			System.out.println(
					"[ApiRateLimit] SKIP non-API"
							+ " method=" + request.getMethod()
							+ " path=" + path
							+ " handler=" + handlerMethod.getBeanType().getSimpleName()
							+ "#" + handlerMethod.getMethod().getName());
			return true;
		}

		if (EXCLUDED_PATHS.contains(path)) {
			System.out.println(
					"[ApiRateLimit] SKIP excluded path=" + path);
			return true;
		}

		if ("GET".equalsIgnoreCase(request.getMethod())
				|| "HEAD".equalsIgnoreCase(request.getMethod())
				|| "OPTIONS".equalsIgnoreCase(request.getMethod())) {
			System.out.println(
					"[ApiRateLimit] SKIP read-only method=" + request.getMethod()
							+ " path=" + path);
			return true;
		}

		// Cloudflare経由の場合は、Cloudflareが付与した接続元IPを使用する。
		String clientIp = request.getHeader("CF-Connecting-IP");

		if (clientIp == null
				|| clientIp.isBlank()
				|| clientIp.length() > 45
				|| !clientIp.matches("[0-9a-fA-F:.]+")) {
			clientIp = request.getRemoteAddr();
		}

		System.out.println(
				"[ApiRateLimit] CHECK"
						+ " method=" + request.getMethod()
						+ " path=" + path
						+ " clientIp=" + clientIp
						+ " handler=" + handlerMethod.getBeanType().getSimpleName()
						+ "#" + handlerMethod.getMethod().getName());

		if (clientIp == null || clientIp.isBlank()) {
			applicationErrorLogService.recordSecurityRejection(
					"Client address could not be determined",
					request);

			response.sendError(
					HttpServletResponse.SC_FORBIDDEN,
					"Client address could not be determined");
			return false;
		}

		long now = System.currentTimeMillis();

		RequestHistory history = requestHistories.computeIfAbsent(
				clientIp, key -> new RequestHistory());

		synchronized (history) {
			history.removeExpiredRequests(now);

			if (history.isRateLimitExceeded(now)) {
				System.out.println(
						"[ApiRateLimit] REJECTED"
								+ " status=429"
								+ " method=" + request.getMethod()
								+ " path=" + path
								+ " clientIp=" + clientIp
								+ " requestsInLastMinute=" + history.requestTimes.size());

				applicationErrorLogService.recordSecurityRejection(
						"API rate limit exceeded; clientIp=" + clientIp,
						request);

				response.setStatus(429);
				response.setContentType("application/json");
				response.setCharacterEncoding("UTF-8");
				response.getWriter().write(
						"{\"error\":\"Too many requests\"}");
				return false;
			}

			history.addRequest(now);
		}

		return true;
	}

	/**
	 * ハンドラーがAPIとして定義されているか判定する。
	 *
	 * クラスに@RestControllerがある場合、またはメソッドに
	 * @ResponseBodyがある場合をAPIとして扱う。
	 */
	private boolean isApiHandler(HandlerMethod handlerMethod) {
		Class<?> beanType = handlerMethod.getBeanType();

		return AnnotatedElementUtils.hasAnnotation(
				beanType, RestController.class)
				|| AnnotatedElementUtils.hasAnnotation(
						beanType, ResponseBody.class)
				|| AnnotatedElementUtils.hasAnnotation(
						handlerMethod.getMethod(), ResponseBody.class);
	}

	/**
	 * コンテキストパスを除いたリクエストパスを取得する。
	 */
	private String getRequestPath(HttpServletRequest request) {
		String contextPath = request.getContextPath();
		String requestUri = request.getRequestURI();

		if (contextPath != null
				&& !contextPath.isEmpty()
				&& requestUri.startsWith(contextPath)) {
			return requestUri.substring(contextPath.length());
		}

		return requestUri;
	}

	/**
	 * 1つのIPアドレスに対するリクエスト時刻を管理する。
	 */
	private static class RequestHistory {

		private final Deque<Long> requestTimes = new ArrayDeque<>();

		/**
		 * 直近60秒より古いリクエスト履歴を削除する。
		 */
		private void removeExpiredRequests(long now) {
			while (!requestTimes.isEmpty()
					&& now - requestTimes.peekFirst() >= MINUTE_LIMIT_MILLIS) {
				requestTimes.removeFirst();
			}
		}

		/**
		 * 最小リクエスト間隔未満のリクエスト、または直近60秒の上限を確認する。
		 */
		private boolean isRateLimitExceeded(long now) {
			if (!requestTimes.isEmpty()
					&& now - requestTimes.peekLast() < MIN_REQUEST_INTERVAL_MILLIS) {
				return true;
			}

			return requestTimes.size() >= MAX_REQUESTS_PER_MINUTE;
		}

		/**
		 * 許可したリクエストの時刻を記録する。
		 */
		private void addRequest(long now) {
			requestTimes.addLast(now);
		}
	}
}