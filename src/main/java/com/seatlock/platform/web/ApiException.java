package com.seatlock.platform.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/**
 * An error we expect and want the client to understand, such as "event not found".
 *
 * <p>The response is an RFC 7807 problem: {@code status}, {@code title}, {@code detail}, plus our own
 * {@code code}. Clients should branch on {@code code}, never on the wording of {@code detail}.
 */
public class ApiException extends ErrorResponseException {

    public ApiException(HttpStatus status, String code, String detail) {
        super(status, problem(status, code, detail), null);
    }

    private static ProblemDetail problem(HttpStatus status, String code, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setProperty("code", code);
        return problem;
    }
}
