package ru.mirea.shinomontazh.backend.controller;

import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import ru.mirea.shinomontazh.backend.audit.AuditService;
import ru.mirea.shinomontazh.backend.domain.Client;
import ru.mirea.shinomontazh.backend.dto.ClientDtos.*;
import ru.mirea.shinomontazh.backend.repository.ClientRepository;

@RestController
@RequestMapping("/api/clients")
public class ClientController {
    private final ClientService service;
    public ClientController(ClientService service){this.service=service;}
    @GetMapping public List<ClientView> all(){return service.all();}
    @GetMapping("/{id}") public ClientView one(@PathVariable Integer id){return service.one(id);}
    @PostMapping @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ClientView> create(@Valid @RequestBody ClientRequest request){
        ClientView c=service.create(request);return ResponseEntity.created(URI.create("/api/clients/"+c.id())).body(c);
    }
    @PutMapping("/{id}") @PreAuthorize("hasRole('ADMIN')")
    public ClientView update(@PathVariable Integer id,@Valid @RequestBody ClientRequest request){return service.update(id,request);}
    @PatchMapping("/{id}/active") @PreAuthorize("hasRole('ADMIN')")
    public ClientView active(@PathVariable Integer id,@Valid @RequestBody ActiveRequest request){return service.active(id,request.active());}
}

@Service
class ClientService {
    private final ClientRepository clients;
    private final AuditService audit;
    ClientService(ClientRepository clients,AuditService audit){this.clients=clients;this.audit=audit;}
    @Transactional(readOnly=true) public List<ClientView> all(){return clients.findAll(Sort.by("id")).stream().map(ClientView::from).toList();}
    @Transactional(readOnly=true) public ClientView one(Integer id){return ClientView.from(get(id));}
    private Client get(Integer id){return clients.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Клиент не найден"));}
    @Transactional public ClientView create(ClientRequest request){
        Client c=clients.saveAndFlush(new Client(request.fullName(),request.phone(),request.email()));
        audit.log("CLIENT_CREATE","CLIENT",null,"Добавлен клиент #"+c.getId());return ClientView.from(c);
    }
    @Transactional public ClientView update(Integer id,ClientRequest request){
        Client c=get(id);c.update(request.fullName(),request.phone(),request.email());clients.flush();
        audit.log("CLIENT_UPDATE","CLIENT",null,"Изменён клиент #"+id);return ClientView.from(c);
    }
    @Transactional public ClientView active(Integer id,boolean enabled){
        Client c=get(id);c.setActive(enabled);clients.flush();
        audit.log("CLIENT_ACTIVE","CLIENT",null,"Клиент #"+id+": active="+enabled);return ClientView.from(c);
    }
}
