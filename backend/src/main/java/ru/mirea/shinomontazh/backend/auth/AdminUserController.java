package ru.mirea.shinomontazh.backend.auth;

import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import ru.mirea.shinomontazh.backend.auth.AdminUserService.*;

@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {
    public record RoleRequest(@NotNull @Pattern(regexp="VIEWER|USER|ADMIN") String role){}
    public record EnabledRequest(@NotNull Boolean enabled){}
    public record UserCreateRequest(@NotBlank @Email String email,@Size(max=120) String displayName,
        @NotNull @Pattern(regexp="VIEWER|USER|ADMIN") String role){}
    public record UserProfileRequest(@NotBlank @Email String email,@Size(max=120) String displayName){}
    private final AdminUserService service;
    public AdminUserController(AdminUserService service){this.service=service;}
    @GetMapping public List<UserView> list(){return service.list();}
    @GetMapping("/page") public UserPage page(@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){return service.page(page,size);}
    @PostMapping public Credentials create(@Valid @RequestBody UserCreateRequest req){return service.create(req.email(),req.displayName(),req.role());}
    @PatchMapping("/{id}/role") public UserView role(@PathVariable Integer id,@Valid @RequestBody RoleRequest req,Authentication auth){return service.changeRole(id,req.role(),auth.getName());}
    @PatchMapping("/{id}/enabled") public UserView enabled(@PathVariable Integer id,@Valid @RequestBody EnabledRequest req,Authentication auth){return service.changeEnabled(id,req.enabled(),auth.getName());}
    @PutMapping("/{id}") public UserView profile(@PathVariable Integer id,@Valid @RequestBody UserProfileRequest req,Authentication auth){return service.profile(id,req.email(),req.displayName(),auth.getName());}
    @PostMapping("/{id}/reset-password") public Credentials reset(@PathVariable Integer id){return service.resetPassword(id);}
}
