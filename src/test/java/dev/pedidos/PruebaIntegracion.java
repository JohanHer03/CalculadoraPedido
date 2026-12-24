package dev.pedidos;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.junit.jupiter.api.Tag;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;

/** Aplicación completa contra un PostgreSQL real. Todas las clases comparten el mismo contexto y contenedor. */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Tag("integracion")
@SpringBootTest
@AutoConfigureMockMvc
@Import(DatosDePrueba.class)
public @interface PruebaIntegracion {
}
