package com.luizmatt.memories.common.exception;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.net.URI;
import java.util.List;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	private static final URI VALIDATION_ERROR_TYPE = URI.create("urn:memories:problem:validation-error");
	private static final URI INVALID_PARAMETER_TYPE = URI.create("urn:memories:problem:invalid-parameter");
	private static final URI NOT_FOUND_TYPE = URI.create("urn:memories:problem:not-found");
	private static final URI INTERNAL_ERROR_TYPE = URI.create("urn:memories:problem:internal-error");

	public record FieldViolation(String field, String message) {
	}

	@Override
	protected ResponseEntity<Object> handleMethodArgumentNotValid(
		MethodArgumentNotValidException ex,
		HttpHeaders headers,
		HttpStatusCode status,
		WebRequest request
	) {
		List<FieldViolation> errors = ex.getBindingResult()
			.getFieldErrors()
			.stream()
			.map(fieldError -> new FieldViolation(fieldError.getField(), fieldError.getDefaultMessage()))
			.toList();

		ProblemDetail problem = createProblem(
			HttpStatus.BAD_REQUEST,
			VALIDATION_ERROR_TYPE,
			"Dados inválidos",
			"Um ou mais campos são inválidos.",
			extractRequestUri(request)
		);
		problem.setProperty("errors", errors);

		return handleExceptionInternal(ex, problem, headers, HttpStatus.BAD_REQUEST, request);
	}

	@Override
	protected ResponseEntity<Object> handleTypeMismatch(
		TypeMismatchException ex,
		HttpHeaders headers,
		HttpStatusCode status,
		WebRequest request
	) {
		String paramName = ex.getPropertyName() != null ? ex.getPropertyName() : "parâmetro";
		ProblemDetail problem = createProblem(
			HttpStatus.BAD_REQUEST,
			INVALID_PARAMETER_TYPE,
			"Parâmetro inválido",
			"O valor informado para '" + paramName + "' é inválido.",
			extractRequestUri(request)
		);

		return handleExceptionInternal(ex, problem, headers, HttpStatus.BAD_REQUEST, request);
	}

	@Override
	protected ResponseEntity<Object> handleHttpMessageNotReadable(
		HttpMessageNotReadableException ex,
		HttpHeaders headers,
		HttpStatusCode status,
		WebRequest request
	) {
		ProblemDetail problem = createProblem(
			HttpStatus.BAD_REQUEST,
			INVALID_PARAMETER_TYPE,
			"Parâmetro inválido",
			"O corpo da requisição é inválido ou está malformado.",
			extractRequestUri(request)
		);

		return handleExceptionInternal(ex, problem, headers, HttpStatus.BAD_REQUEST, request);
	}

	@ExceptionHandler(InvalidParameterException.class)
	public ResponseEntity<ProblemDetail> handleInvalidParameter(
		InvalidParameterException ex,
		HttpServletRequest request
	) {
		ProblemDetail problem = createProblem(
			HttpStatus.BAD_REQUEST,
			INVALID_PARAMETER_TYPE,
			"Parâmetro inválido",
			ex.getMessage(),
			URI.create(request.getRequestURI())
		);
		return ResponseEntity.status(HttpStatus.BAD_REQUEST)
			.contentType(MediaType.APPLICATION_PROBLEM_JSON)
			.body(problem);
	}

	@ExceptionHandler(ConstraintViolationException.class)
	public ResponseEntity<ProblemDetail> handleConstraintViolation(
		ConstraintViolationException ex,
		HttpServletRequest request
	) {
		ProblemDetail problem = createProblem(
			HttpStatus.BAD_REQUEST,
			INVALID_PARAMETER_TYPE,
			"Parâmetro inválido",
			"Um ou mais parâmetros da requisição são inválidos.",
			URI.create(request.getRequestURI())
		);
		return ResponseEntity.status(HttpStatus.BAD_REQUEST)
			.contentType(MediaType.APPLICATION_PROBLEM_JSON)
			.body(problem);
	}

	@ExceptionHandler(ResourceNotFoundException.class)
	public ResponseEntity<ProblemDetail> handleResourceNotFound(
		ResourceNotFoundException ex,
		HttpServletRequest request
	) {
		ProblemDetail problem = createProblem(
			HttpStatus.NOT_FOUND,
			NOT_FOUND_TYPE,
			"Recurso não encontrado",
			ex.getMessage(),
			URI.create(request.getRequestURI())
		);
		return ResponseEntity.status(HttpStatus.NOT_FOUND)
			.contentType(MediaType.APPLICATION_PROBLEM_JSON)
			.body(problem);
	}

	@ExceptionHandler(Exception.class)
	public ResponseEntity<ProblemDetail> handleUnexpectedException(
		Exception ex,
		HttpServletRequest request
	) {
		log.error("Unhandled exception processing {} {}", request.getMethod(), request.getRequestURI(), ex);

		ProblemDetail problem = createProblem(
			HttpStatus.INTERNAL_SERVER_ERROR,
			INTERNAL_ERROR_TYPE,
			"Erro interno",
			"Ocorreu um erro inesperado. Tente novamente mais tarde.",
			URI.create(request.getRequestURI())
		);
		return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
			.contentType(MediaType.APPLICATION_PROBLEM_JSON)
			.body(problem);
	}

	private static ProblemDetail createProblem(
		HttpStatus status,
		URI type,
		String title,
		String detail,
		URI instance
	) {
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
		problem.setType(type);
		problem.setTitle(title);
		if (instance != null) {
			problem.setInstance(instance);
		}
		return problem;
	}

	private static URI extractRequestUri(WebRequest request) {
		if (request instanceof ServletWebRequest servletWebRequest) {
			return URI.create(servletWebRequest.getRequest().getRequestURI());
		}
		return null;
	}
}
