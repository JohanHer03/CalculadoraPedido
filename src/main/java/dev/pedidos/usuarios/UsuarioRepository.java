package dev.pedidos.usuarios;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

	Optional<Usuario> findByUsuario(String usuario);

	Optional<Usuario> findFirstByRolAndActivoTrueOrderById(Rol rol);

	List<Usuario> findAllByOrderByActivoDescNombreAsc();
}
