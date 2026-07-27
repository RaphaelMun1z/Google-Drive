package google_drive.services;

import google_drive.dtos.req.LoginRequest;
import google_drive.dtos.req.RegisterRequest;
import google_drive.dtos.res.AuthResponse;
import google_drive.dtos.res.UserResponse;
import google_drive.entities.User;
import google_drive.exceptions.BusinessException;
import google_drive.repositories.UserRepository;
import google_drive.security.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(
        UserRepository userRepository,
        PasswordEncoder passwordEncoder,
        JwtService jwtService
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    public AuthResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase();

        if (userRepository.existsByEmail(email)) {
            throw new BusinessException(
                HttpStatus.CONFLICT,
                "E-mail já cadastrado"
            );
        }

        User user = new User();
        user.setName(request.name().trim());
        user.setEmail(email);
        user.setPasswordHash(
            passwordEncoder.encode(request.password())
        );
        user.setCreatedAt(LocalDateTime.now());

        user = userRepository.save(user);

        String token = jwtService.generate(
            user.getId(),
            user.getEmail()
        );

        return new AuthResponse(
            token,
            UserResponse.from(user)
        );
    }

    public AuthResponse login(LoginRequest request) {
        String email = request.email().trim().toLowerCase();

        User user = userRepository.findByEmail(email)
            .orElseThrow(() ->
                new BusinessException(
                    HttpStatus.UNAUTHORIZED,
                    "Credenciais inválidas"
                )
            );

        if (!passwordEncoder.matches(
            request.password(),
            user.getPasswordHash()
        )) {
            throw new BusinessException(
                HttpStatus.UNAUTHORIZED,
                "Credenciais inválidas"
            );
        }

        String token = jwtService.generate(
            user.getId(),
            user.getEmail()
        );

        return new AuthResponse(
            token,
            UserResponse.from(user)
        );
    }
}