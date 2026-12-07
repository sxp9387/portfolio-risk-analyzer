package dev.sumitpaudel.risk.web;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import dev.sumitpaudel.risk.market.MarketDataException;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    ProblemDetail handleApi(ApiException ex) {
        return problem(ex.getStatus(), ex.getCode(), ex.getMessage());
    }

    @ExceptionHandler(MarketDataException.class)
    ProblemDetail handleMarketData(MarketDataException ex) {
        return switch (ex.getReason()) {
            case UNKNOWN_SYMBOL -> problem(HttpStatus.UNPROCESSABLE_CONTENT, "unknown_symbol", ex.getMessage());
            case RATE_LIMITED -> problem(HttpStatus.SERVICE_UNAVAILABLE, "rate_limited", ex.getMessage());
            case UNAVAILABLE -> problem(HttpStatus.BAD_GATEWAY, "market_data_unavailable", ex.getMessage());
        };
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail handleUnexpected(Exception ex) {
        log.error("Unhandled exception", ex);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "internal_error", "An unexpected error occurred.");
    }

    private static ProblemDetail problem(HttpStatus status, String code, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setProperty("code", code);
        return problem;
    }
}
