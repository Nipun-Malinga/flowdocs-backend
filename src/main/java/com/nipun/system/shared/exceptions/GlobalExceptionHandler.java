package com.nipun.system.shared.exceptions;

import com.nipun.system.auth.exceptions.BadCredentialsException;
import com.nipun.system.auth.exceptions.InvalidJwtTokenException;
import com.nipun.system.auth.exceptions.JwtTokenNotFoundException;
import com.nipun.system.document.base.exceptions.DocumentNotFoundException;
import com.nipun.system.document.branch.exceptions.BranchNotFoundException;
import com.nipun.system.document.branch.exceptions.BranchTitleAlreadyExistsException;
import com.nipun.system.document.diff.exceptions.PatchFailedException;
import com.nipun.system.document.folder.exceptions.FolderNotFoundException;
import com.nipun.system.document.permission.exceptions.ReadOnlyDocumentException;
import com.nipun.system.document.branch.exceptions.CollaborativeDocumentException;
import com.nipun.system.document.permission.exceptions.UnauthorizedDocumentException;
import com.nipun.system.document.template.exceptions.TemplateNotFoundException;
import com.nipun.system.document.trash.exceptions.TrashAlreadyExistsException;
import com.nipun.system.document.trash.exceptions.TrashNotFoundException;
import com.nipun.system.document.trash.exceptions.UnauthorizedBranchDeletionException;
import com.nipun.system.document.version.exceptions.VersionNotFoundException;
import com.nipun.system.filemanager.exceptions.FileUploadFailedException;
import com.nipun.system.filemanager.exceptions.InvalidFileTypeException;
import com.nipun.system.user.exceptions.EmailAlreadyRegisteredException;
import com.nipun.system.user.exceptions.UserNotFoundException;
import com.nipun.system.user.exceptions.UsernameAlreadyExistsException;
import io.github.resilience4j.ratelimiter.RequestNotPermitted;
import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler({JwtTokenNotFoundException.class, InvalidJwtTokenException.class})
    public ProblemDetail handleInvalidAuthenticationToken(RuntimeException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, exception.getMessage());
    }

    @ExceptionHandler({BadCredentialsException.class, AuthenticationException.class})
    public ProblemDetail handleBadCredentialsException() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, "Invalid credentials.");
    }

    @ExceptionHandler(LockedException.class)
    public ProblemDetail handleLockedException() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, "User account is locked.");
    }

    @ExceptionHandler({
            UserNotFoundException.class, DocumentNotFoundException.class, BranchNotFoundException.class,
            FolderNotFoundException.class, VersionNotFoundException.class, TemplateNotFoundException.class,
            TrashNotFoundException.class
    })
    public ProblemDetail handleResourceNotFound(RuntimeException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler({
            UnauthorizedDocumentException.class, ReadOnlyDocumentException.class, UnauthorizedOperationException.class
    })
    public ProblemDetail handleForbiddenOperation(RuntimeException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, exception.getMessage());
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail handleAccessDeniedException() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN,
                "You do not have permission to access this resource.");
    }

    @ExceptionHandler({
            UsernameAlreadyExistsException.class, EmailAlreadyRegisteredException.class,
            BranchTitleAlreadyExistsException.class, TrashAlreadyExistsException.class,
            CollaborativeDocumentException.class
    })
    public ProblemDetail handleConflict(RuntimeException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, exception.getMessage());
    }

    @ExceptionHandler({IllegalArgumentException.class, InvalidFileTypeException.class, UnauthorizedBranchDeletionException.class})
    public ProblemDetail handleBadRequest(RuntimeException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    @ExceptionHandler(RequestNotPermitted.class)
    public ProblemDetail handleRateLimit() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS,
                "Too many requests. Please try again later.");
    }

    @ExceptionHandler({PatchFailedException.class, FileUploadFailedException.class, Exception.class})
    public ProblemDetail handleUnexpectedException(Exception exception) {
        log.error("Request processing failed", exception);
        return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR,
                "An unexpected error occurred. Please try again later.");
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException exception,
            @NonNull HttpHeaders headers,
            @NonNull HttpStatusCode status,
            @NonNull WebRequest request
    ) {
        Map<String, String> errors = new LinkedHashMap<>();
        exception.getBindingResult().getFieldErrors()
                .forEach(error -> errors.put(error.getField(), error.getDefaultMessage()));

        var problem = ProblemDetail.forStatusAndDetail(status, "Request validation failed.");
        problem.setProperty("errors", errors);
        return handleExceptionInternal(exception, problem, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleTypeMismatch(
            @NonNull TypeMismatchException exception,
            @NonNull HttpHeaders headers,
            @NonNull HttpStatusCode status,
            @NonNull WebRequest request
    ) {
        var problem = ProblemDetail.forStatusAndDetail(status, "Invalid request datatype.");
        return handleExceptionInternal(exception, problem, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            @NonNull HttpMessageNotReadableException exception,
            @NonNull HttpHeaders headers,
            @NonNull HttpStatusCode status,
            @NonNull WebRequest request
    ) {
        var problem = ProblemDetail.forStatusAndDetail(status, "Malformed JSON or missing request body.");
        return handleExceptionInternal(exception, problem, headers, status, request);
    }
}
