package com.tecsolutions.Veterinaria.services;

import com.tecsolutions.Veterinaria.dto.ClienteDTO;
import com.tecsolutions.Veterinaria.mapper.ClienteMapper;
import com.tecsolutions.Veterinaria.model.Cliente;
import com.tecsolutions.Veterinaria.model.RolEnum;
import com.tecsolutions.Veterinaria.model.Usuario;
import com.tecsolutions.Veterinaria.repository.ClienteRepository;
import com.tecsolutions.Veterinaria.repository.UsuarioRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@Service
@Transactional
public class ClienteService {

    private final ClienteRepository clienteRepository;
    private final UsuarioRepository usuarioRepository;
    private final ClienteMapper clienteMapper;
    private final PasswordEncoder passwordEncoder;
    private final UsuarioService usuarioService;

    public ClienteService(
            ClienteRepository clienteRepository,
            UsuarioRepository usuarioRepository,
            ClienteMapper clienteMapper,
            PasswordEncoder passwordEncoder,
            UsuarioService usuarioService) {
        this.clienteRepository = clienteRepository;
        this.usuarioRepository = usuarioRepository;
        this.clienteMapper = clienteMapper;
        this.passwordEncoder = passwordEncoder;
        this.usuarioService = usuarioService;
    }

    @Transactional(readOnly = true)
    public List<ClienteDTO> listarClientes(int skip, int limit) {
        return clienteRepository.findAll().stream()
                .skip(Math.max(0, skip))
                .limit(limit > 0 ? limit : 100)
                .map(clienteMapper::toDTO)
                .toList();
    }

    @Transactional(readOnly = true)
    public ClienteDTO obtenerClientePorId(Long id) {
        Cliente cliente = clienteRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Cliente no encontrado"
                ));
        return clienteMapper.toDTO(cliente);
    }

    public ClienteDTO crearCliente(ClienteDTO dto) {
        boolean hasUsername = dto.getUsername() != null && !dto.getUsername().isBlank();
        boolean hasPassword = dto.getPassword() != null && !dto.getPassword().isBlank();

        if (hasUsername != hasPassword) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Debe indicar usuario y contraseña para crear la cuenta de acceso"
            );
        }

        String normalizedEmail;
        if (hasUsername) {
            if (usuarioRepository.existsByUsername(dto.getUsername())) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "El usuario ya existe"
                );
            }
            normalizedEmail = usuarioService.normalizeAndEnsureUniqueEmail(dto.getEmail(), null);
        } else {
            normalizedEmail = UsuarioService.normalizeEmail(dto.getEmail());
        }

        validarDniYTelefonoUnicos(dto.getDni(), dto.getTelefono(), "El DNI o Teléfono ya está registrado");

        Usuario nuevoUsuario = null;
        if (hasUsername && hasPassword) {
            nuevoUsuario = new Usuario();
            nuevoUsuario.setUsername(dto.getUsername());
            nuevoUsuario.setHashedPassword(passwordEncoder.encode(dto.getPassword()));
            nuevoUsuario.setRol(RolEnum.CLIENTE);
            nuevoUsuario.setIsActive(true);
            nuevoUsuario.setEmail(normalizedEmail);
            nuevoUsuario = usuarioRepository.save(nuevoUsuario);
        }

        Cliente cliente = clienteMapper.toEntity(dto);
        cliente.setEmail(normalizedEmail);
        if (nuevoUsuario != null) {
            cliente.setUsuario(nuevoUsuario);
        }

        Cliente guardado = clienteRepository.save(cliente);
        return clienteMapper.toDTO(guardado);
    }

    public Map<String, String> eliminarCliente(Long id) {
        Cliente cliente = clienteRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Cliente no encontrado"
                ));

        clienteRepository.delete(cliente);
        return Map.of("detail", "Cliente eliminado");
    }

    @Transactional(readOnly = true)
    public ClienteDTO obtenerClienteActual(String currentUsername) {
        Usuario usuario = usuarioRepository.findByUsername(currentUsername)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "No existe un perfil de cliente asociado a este usuario"
                ));

        Cliente cliente = clienteRepository.findByUsuarioId(usuario.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "No existe un perfil de cliente asociado a este usuario"
                ));

        return clienteMapper.toDTO(cliente);
    }

    public ClienteDTO actualizarFotoClienteActual(String currentUsername, String fotoBase64) {
        Usuario usuario = usuarioRepository.findByUsername(currentUsername)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "No existe un perfil de cliente asociado a este usuario"
                ));

        Cliente cliente = clienteRepository.findByUsuarioId(usuario.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "No existe un perfil de cliente asociado a este usuario"
                ));

        cliente.setFotoUrl(fotoBase64);
        Cliente guardado = clienteRepository.save(cliente);
        return clienteMapper.toDTO(guardado);
    }

    public ClienteDTO completarPerfilCliente(String currentUsername, ClienteDTO dto) {
        Usuario usuario = usuarioRepository.findByUsername(currentUsername)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Usuario no encontrado"
                ));

        if (clienteRepository.findByUsuarioId(usuario.getId()).isPresent()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "El usuario ya tiene un perfil de cliente registrado"
            );
        }

        String nombre = dto.getNombre() != null ? dto.getNombre().trim() : "";
        String dni = dto.getDni() != null ? dto.getDni().trim() : "";
        String telefono = dto.getTelefono() != null ? dto.getTelefono().trim() : "";

        if (nombre.isEmpty() || dni.isEmpty() || telefono.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Nombre, DNI y teléfono son obligatorios"
            );
        }

        validarDniYTelefonoUnicos(dni, telefono, "DNI o Teléfono ya registrado");

        Cliente cliente = new Cliente();
        cliente.setNombre(nombre);
        cliente.setDni(dni);
        cliente.setTelefono(telefono);
        cliente.setEmail(usuario.getEmail());
        cliente.setUsuario(usuario);

        Cliente guardado = clienteRepository.save(cliente);
        return clienteMapper.toDTO(guardado);
    }

    private void validarDniYTelefonoUnicos(String dni, String telefono, String errorMessage) {
        boolean dniExists = dni != null && !dni.isBlank()
                && clienteRepository.findByDni(dni).isPresent();
        boolean telExists = telefono != null && !telefono.isBlank()
                && clienteRepository.findByTelefono(telefono).isPresent();

        if (dniExists || telExists) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, errorMessage);
        }
    }
}
