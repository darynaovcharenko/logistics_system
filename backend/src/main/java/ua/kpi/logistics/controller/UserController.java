package ua.kpi.logistics.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import ua.kpi.logistics.dto.Dto.UserCreate;
import ua.kpi.logistics.dto.Dto.UserDto;
import ua.kpi.logistics.entity.AppUser;
import ua.kpi.logistics.entity.Role;
import ua.kpi.logistics.repo.UnitRepo;
import ua.kpi.logistics.repo.UserRepo;
import ua.kpi.logistics.service.AuditService;
import ua.kpi.logistics.service.CurrentUser;

import java.util.List;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserRepo users;
    private final UnitRepo units;
    private final PasswordEncoder encoder;
    private final CurrentUser currentUser;
    private final AuditService audit;

    public UserController(UserRepo users, UnitRepo units, PasswordEncoder encoder, CurrentUser currentUser, AuditService audit) {
        this.users = users;
        this.units = units;
        this.encoder = encoder;
        this.currentUser = currentUser;
        this.audit = audit;
    }

    @GetMapping
    public List<UserDto> list() {
        return users.findAll().stream().map(this::toDto).toList();
    }

    @PostMapping
    public UserDto create(@RequestBody UserCreate req) {
        if (req.email() == null || !req.email().contains("@")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Некоректний email");
        }
        if (req.password() == null || req.password().length() < 8) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Пароль має містити щонайменше 8 символів");
        }
        String email = req.email().trim().toLowerCase();
        if (users.findByEmail(email).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Користувач із таким email уже існує");
        }
        Role role;
        try {
            role = Role.valueOf(req.role());
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Невідома роль");
        }
        AppUser u = new AppUser();
        u.setEmail(email);
        u.setFullName(req.fullName());
        u.setRole(role);
        u.setPasswordHash(encoder.encode(req.password()));
        if (role == Role.USER) {
            if (req.unitId() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Для ролі USER потрібно вибрати підрозділ");
            }
            u.setUnit(units.findById(req.unitId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Підрозділ не знайдено")));
        }
        users.save(u);
        audit.log(currentUser.get().getEmail(), "USER_CREATE", email + " (" + role + ")");
        return toDto(u);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        AppUser me = currentUser.get();
        if (me.getId().equals(id)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Не можна видалити самого себе");
        }
        AppUser u = users.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Користувача не знайдено"));
        users.delete(u);
        audit.log(me.getEmail(), "USER_DELETE", u.getEmail());
    }

    private UserDto toDto(AppUser u) {
        return new UserDto(u.getId(), u.getEmail(), u.getFullName(), u.getRole().name(),
                u.getUnit() == null ? null : u.getUnit().getId(), u.getUnit() == null ? null : u.getUnit().getName());
    }
}
