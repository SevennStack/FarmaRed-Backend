package com.farmared.servicio;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.farmared.dominio.excepcion.DatoDuplicadoException;
import com.farmared.dominio.excepcion.DatoInvalidoException;
import com.farmared.dominio.excepcion.NoEncontradoException;
import com.farmared.dominio.excepcion.UltimoAdministradorException;
import com.farmared.dominio.modelo.Rol;
import com.farmared.dominio.modelo.Sucursal;
import com.farmared.dominio.modelo.Usuario;
import com.farmared.repositorio.SesionRepository;
import com.farmared.repositorio.SucursalRepository;
import com.farmared.repositorio.UsuarioRepository;
import com.farmared.servicio.dto.DatosUsuario;
import com.farmared.servicio.dto.ModificacionUsuario;
import com.farmared.servicio.dto.RegistroUsuario;

@Service
public class UsuarioService {

    private static final int CONTRASENA_MINIMA = 8;
    /** BCrypt no admite más. Una letra con tilde ocupa dos. */
    private static final int CONTRASENA_MAXIMA_BYTES = 72;

    private final UsuarioRepository usuarios;
    private final SucursalRepository sucursales;
    private final SesionRepository sesiones;
    private final PasswordEncoder codificador;
    private final Clock reloj;

    public UsuarioService(UsuarioRepository usuarios, SucursalRepository sucursales, SesionRepository sesiones,
            PasswordEncoder codificador, Clock reloj) {
        this.usuarios = usuarios;
        this.sucursales = sucursales;
        this.sesiones = sesiones;
        this.codificador = codificador;
        this.reloj = reloj;
    }

    /** Crea al administrador por defecto solo si no hay ninguno (RN-12). */
    @Transactional
    public void crearAdministradorInicial(String nombreUsuario, String contrasena) {
        if (usuarios.existsByRol(Rol.ADMINISTRADOR_GENERAL)) {
            return;
        }
        if (nombreUsuario.isBlank()) {
            throw new DatoInvalidoException("nombreUsuario", "Falta el usuario del administrador inicial.");
        }
        usuarios.save(new Usuario("Administrador general", nombreUsuario, cifrar(contrasena),
                Rol.ADMINISTRADOR_GENERAL, null));
    }

    @Transactional
    public DatosUsuario registrar(RegistroUsuario datos) {
        if (usuarios.existsByNombreUsuario(Usuario.normalizar(datos.nombreUsuario()))) {
            throw usuarioRepetido();
        }
        Usuario usuario = new Usuario(datos.nombreCompleto(), datos.nombreUsuario(), cifrar(datos.contrasena()),
                datos.rol(), buscarSucursal(datos.sucursalId()));
        return new DatosUsuario(usuarios.save(usuario));
    }

    @Transactional(readOnly = true)
    public List<DatosUsuario> consultar() {
        return usuarios.findAllByOrderByNombreCompleto().stream().map(DatosUsuario::new).toList();
    }

    @Transactional
    public DatosUsuario modificar(Long id, ModificacionUsuario datos) {
        Usuario usuario = buscar(id);
        if (usuarios.existsByNombreUsuarioAndIdNot(Usuario.normalizar(datos.nombreUsuario()), id)) {
            throw usuarioRepetido();
        }
        if (datos.rol() != Rol.ADMINISTRADOR_GENERAL) {
            exigirOtroAdministrador(usuario);
        }
        Sucursal sucursal = buscarSucursal(datos.sucursalId());
        boolean cambiaContrasena = datos.contrasena() != null && !datos.contrasena().isEmpty();
        String cifrada = cambiaContrasena ? cifrar(datos.contrasena()) : usuario.getContrasenaCifrada();
        boolean cambiaAcceso = cambiaContrasena || usuario.getRol() != datos.rol()
                || sucursal != null && !usuario.perteneceA(sucursal);

        usuario.modificar(datos.nombreCompleto(), datos.nombreUsuario(), datos.rol(), sucursal);
        usuario.cambiarContrasena(cifrada);
        if (cambiaAcceso) {
            cerrarSesiones(usuario);
        }
        return new DatosUsuario(usuario);
    }

    /** Lo deja inactivo y sin acceso de inmediato, y conserva sus operaciones. */
    @Transactional
    public DatosUsuario desactivar(Long id) {
        Usuario usuario = buscar(id);
        exigirOtroAdministrador(usuario);
        usuario.desactivar();
        cerrarSesiones(usuario);
        return new DatosUsuario(usuario);
    }

    private Usuario buscar(Long id) {
        return usuarios.findById(id).orElseThrow(() -> new NoEncontradoException("El usuario no existe."));
    }

    /** Si el usuario es administrador activo, debe haber otro (HU-05). */
    private void exigirOtroAdministrador(Usuario usuario) {
        if (usuario.getRol() == Rol.ADMINISTRADOR_GENERAL && usuario.isActivo()
                && usuarios.findByRolAndActivoTrue(Rol.ADMINISTRADOR_GENERAL).size() <= 1) {
            throw new UltimoAdministradorException();
        }
    }

    private void cerrarSesiones(Usuario usuario) {
        LocalDateTime ahora = LocalDateTime.now(reloj);
        sesiones.findByUsuarioIdAndFechaCierreIsNull(usuario.getId()).forEach(sesion -> sesion.cerrar(ahora));
    }

    private Sucursal buscarSucursal(Long id) {
        if (id == null) {
            return null;
        }
        return sucursales.findById(id)
                .orElseThrow(() -> new DatoInvalidoException("sucursalId", "La sucursal elegida no existe."));
    }

    private static DatoDuplicadoException usuarioRepetido() {
        return new DatoDuplicadoException("El nombre de usuario ya existe.");
    }

    private String cifrar(String contrasena) {
        if (contrasena.length() < CONTRASENA_MINIMA) {
            throw new DatoInvalidoException("contrasena", "La contraseña debe tener al menos 8 caracteres.");
        }
        if (contrasena.getBytes(StandardCharsets.UTF_8).length > CONTRASENA_MAXIMA_BYTES) {
            throw new DatoInvalidoException("contrasena", "La contraseña es demasiado larga.");
        }
        return codificador.encode(contrasena);
    }
}
