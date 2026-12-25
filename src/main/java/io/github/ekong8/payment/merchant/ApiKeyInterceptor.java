package io.github.ekong8.payment.merchant;

import io.github.ekong8.payment.common.ApiException;
import io.github.ekong8.payment.common.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/** 컨트롤러보다 먼저 실행되어 API 키로 어느 가맹점의 요청인지 확인합니다. */
@Component
public class ApiKeyInterceptor implements HandlerInterceptor {

    public static final String HEADER = "X-API-KEY";
    public static final String MERCHANT = "merchant";

    private final MerchantRepository merchants;

    public ApiKeyInterceptor(MerchantRepository merchants) {
        this.merchants = merchants;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String apiKey = request.getHeader(HEADER);
        if (apiKey == null) {
            throw new ApiException(ErrorCode.INVALID_API_KEY);
        }
        Merchant merchant = merchants.findByApiKeyHash(ApiKeys.hash(apiKey))
                .orElseThrow(() -> new ApiException(ErrorCode.INVALID_API_KEY));
        request.setAttribute(MERCHANT, merchant);
        return true;
    }
}
