package dev.pedidos.web;

import java.io.IOException;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

import dev.pedidos.ReglaNegocioException;
import jakarta.servlet.http.HttpServletResponse;

/** Una regla que ningún formulario atendió significa que se pidió un producto o usuario que no existe. */
@ControllerAdvice(annotations = Controller.class)
class ManejadorErroresPaginas {

	@ExceptionHandler(ReglaNegocioException.class)
	void noExiste(HttpServletResponse respuesta) throws IOException {
		respuesta.sendError(HttpStatus.NOT_FOUND.value());
	}
}
