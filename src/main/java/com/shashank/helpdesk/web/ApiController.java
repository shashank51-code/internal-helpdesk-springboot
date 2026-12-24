package com.shashank.helpdesk.web;

import com.shashank.helpdesk.domain.*;
import com.shashank.helpdesk.service.TicketService;
import com.shashank.helpdesk.service.AccountService;
import com.shashank.helpdesk.web.ApiModels.*;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
import java.net.URI;
import java.security.Principal;
import java.util.*;

@RestController
@RequestMapping("/api")
public class ApiController {
    private final TicketService service; private final AccountService accounts;
    public ApiController(TicketService service, AccountService accounts){this.service=service;this.accounts=accounts;}
    @PostMapping("/signup") public ResponseEntity<UserView> signup(@Valid @RequestBody Signup input){return ResponseEntity.status(HttpStatus.CREATED).body(accounts.signup(input));}
    @GetMapping("/csrf") public Map<String,String> csrf(CsrfToken token){return Map.of("headerName",token.getHeaderName(),"token",token.getToken());}
    @GetMapping("/session") public UserView session(Principal p){return service.session(p.getName());}
    @GetMapping("/staff") public List<UserView> staff(Principal p){return service.staff(p.getName());}
    @GetMapping("/dashboard") public Dashboard dashboard(Principal p){return service.dashboard(p.getName());}
    @GetMapping("/tickets") public PageView<TicketView> list(Principal p,@RequestParam(required=false) String q,
        @RequestParam(required=false) TicketStatus status,@RequestParam(required=false) Priority priority,
        @RequestParam(required=false) Category category,@RequestParam(required=false) Long assigneeId,
        @RequestParam(defaultValue="false") boolean unassigned,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){
        return service.list(p.getName(),q,status,priority,category,assigneeId,unassigned,page,size);
    }
    @PostMapping("/tickets") public ResponseEntity<TicketView> create(Principal p,@Valid @RequestBody CreateTicket input){
        var created=service.create(p.getName(),input);return ResponseEntity.created(URI.create("/api/tickets/"+created.id())).body(created);
    }
    @GetMapping("/tickets/{id}") public TicketView get(Principal p,@PathVariable Long id){return service.get(p.getName(),id);}
    @PatchMapping("/tickets/{id}/assignment") public TicketView assign(Principal p,@PathVariable Long id,@Valid @RequestBody Assignment input){return service.assign(p.getName(),id,input);}
    @PatchMapping("/tickets/{id}/status") public TicketView status(Principal p,@PathVariable Long id,@Valid @RequestBody StatusChange input){return service.transition(p.getName(),id,input);}
    @PatchMapping("/tickets/{id}/priority") public TicketView priority(Principal p,@PathVariable Long id,@Valid @RequestBody PriorityChange input){return service.changePriority(p.getName(),id,input);}
    @GetMapping("/tickets/{id}/comments") public List<CommentView> comments(Principal p,@PathVariable Long id,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="100") int size){return service.comments(p.getName(),id,page,size);}
    @PostMapping("/tickets/{id}/comments") public ResponseEntity<CommentView> comment(Principal p,@PathVariable Long id,@Valid @RequestBody NewComment input){return ResponseEntity.status(HttpStatus.CREATED).body(service.comment(p.getName(),id,input));}
    @GetMapping("/tickets/{id}/history") public List<EventView> history(Principal p,@PathVariable Long id,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="100") int size){return service.history(p.getName(),id,page,size);}
}
