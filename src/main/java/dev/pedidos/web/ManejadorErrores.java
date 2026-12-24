package dev.pedidos.web;

import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import dev.pedidos.archivo.ArchivoInvalidoException;
import dev.pedidos.archivo.FormatoNoSoportadoException;

/** Traduce los errores a {@code application/problem+json} (RFC 9457) con mensajes para el usuario. */
@RestControllerAdvice(annotations = RestController.class)
class ManejadorErrores extends ResponseEntityExceptionHandler {

	@ExceptionHandler
	ProblemDetail archivoInvalido(ArchivoInvalidoException ex) {
		ProblemDetail problema = problema(HttpStatus.UNPROCESSABLE_CONTENT, "Archivo con errores", ex.getMessage());
		problema.setProperty("errores", ex.errores());
		return problema;
	}

	@ExceptionHandler
	ProblemDetail formatoNoSoportado(FormatoNoSoportadoException ex) {
		return problema(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Formato no soportado", ex.getMessage());
	}

	@Override
	protected @Nullable ResponseEntity<Object> handleMaxUploadSizeExceededException(
			MaxUploadSizeExceededException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		ProblemDetail problema = problema(HttpStatus.CONTENT_TOO_LARGE, "Archivo demasiado grande", "El archivo puede pesar hasta 5 MB.");
		return handleExceptionInternal(ex, problema, headers, HttpStatus.CONTENT_TOO_LARGE, request);
	}

	@Override
	protected @Nullable ResponseEntity<Object> handleMissingServletRequestPart(
			MissingServletRequestPartException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		ProblemDetail problema = problema(HttpStatus.BAD_REQUEST, "Falta el archivo", "Elige un archivo .csv o .xlsx.");
		return handleExceptionInternal(ex, problema, headers, status, request);
	}

	@Override
	protected @Nullable ResponseEntity<Object> handleHandlerMethodValidationException(
			HandlerMethodValidationException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		String parametros = ex.getParameterValidationResults().stream()
				.map(resultado -> resultado.getMethodParameter().getParameterName())
				.collect(Collectors.joining(", "));
		ProblemDetail problema = problema(HttpStatus.BAD_REQUEST, "Parámetros fuera de rango",
				"Revisa %s: los días van de 1 a 365, y los de entrega y seguridad pueden ser 0.".formatted(parametros));
		return handleExceptionInternal(ex, problema, headers, status, request);
	}

	private static ProblemDetail problema(HttpStatus estado, String titulo, String detalle) {
		ProblemDetail problema = ProblemDetail.forStatusAndDetail(estado, detalle);
		problema.setTitle(titulo);
		return problema;
	}
}
