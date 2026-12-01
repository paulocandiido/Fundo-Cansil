package com.curso.repositories;
import com.curso.domains.Usuario; import com.curso.domains.enums.Papel; import org.springframework.data.jpa.repository.JpaRepository; import java.util.Optional;
public interface UsuarioRepository extends JpaRepository<Usuario,Long>{ Optional<Usuario> findByEmailIgnoreCase(String email); boolean existsByEmailIgnoreCase(String email); boolean existsByCpf(String cpf);
 boolean existsByIdAndPapelAndAtivoTrue(Long id, Papel papel);
 long countByPapelAndAtivoTrue(Papel papel);
 @org.springframework.data.jpa.repository.Query(value = "select id from administracao_lock where id = 1 for update", nativeQuery = true)
 Integer bloquearAdministracao();
 @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
 @org.springframework.data.jpa.repository.Query("select u from Usuario u where u.id=:id")
 Optional<Usuario> bloquear(@org.springframework.data.repository.query.Param("id") Long id);
}
