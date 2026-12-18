package ua.kpi.logistics.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import ua.kpi.logistics.config.JwtService;
import ua.kpi.logistics.dto.Dto.LoginRequest;
import ua.kpi.logistics.dto.Dto.LoginResponse;
import ua.kpi.logistics.entity.AppUser;
import ua.kpi.logistics.repo.UserRepo;
import ua.kpi.logistics.service.AuditService;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserRepo users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final AuditService audit;

    public AuthController(UserRepo users, PasswordEncoder encoder, JwtService jwt, AuditService audit) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
        this.audit = audit;
    }

    @PostMapping("/login")
    public LoginResponse login(@RequestBody LoginRequest req) {
        AppUser user = users.findByEmail(req.email() == null ? "" : req.email().trim().toLowerCase())
                .orElse(null);
        if (user == null || !encoder.matches(req.password() == null ? "" : req.password(), user.getPasswordHash())) {
            audit.log(String.valueOf(req.email()), "LOGIN_FAILED", "");
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Неправильний логін або пароль");
        }
        audit.log(user.getEmail(), "LOGIN", "");
        String token = jwt.createToken(user.getEmail(), user.getRole().name());
        return new LoginResponse(token, user.getRole().name(), user.getFullName(),
                user.getUnit() == null ? null : user.getUnit().getId());
    }
}
