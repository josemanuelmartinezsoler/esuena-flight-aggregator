package com.esuena.search.api;

import com.esuena.search.domain.model.InvalidSearchCriteriaException;
import com.esuena.search.infrastructure.cursor.InvalidPageCursorException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class SearchApiExceptionHandler {

    @ExceptionHandler(InvalidSearchCriteriaException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ProblemDetail rejectInvalidCriteria(InvalidSearchCriteriaException invalidCriteria) {
        return badRequest("Invalid search", invalidCriteria.getMessage());
    }

    @ExceptionHandler(InvalidPageCursorException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ProblemDetail rejectInvalidCursor(InvalidPageCursorException invalidCursor) {
        return badRequest("Invalid cursor", invalidCursor.getMessage());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ProblemDetail rejectParameterOfWrongType(MethodArgumentTypeMismatchException wrongType) {
        return badRequest("Invalid parameter", "'" + wrongType.getName() + "' must be a number");
    }

    private ProblemDetail badRequest(String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detail);
        problem.setTitle(title);
        return problem;
    }
}
