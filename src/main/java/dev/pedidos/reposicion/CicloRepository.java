package dev.pedidos.reposicion;

import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

interface CicloRepository extends JpaRepository<Ciclo, Long> {

	@EntityGraph(attributePaths = "usuario")
	Optional<Ciclo> findFirstByOrderByIdDesc();
}
