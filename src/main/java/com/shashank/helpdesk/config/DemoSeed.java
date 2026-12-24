package com.shashank.helpdesk.config;

import com.shashank.helpdesk.domain.*;
import com.shashank.helpdesk.repo.*;
import com.shashank.helpdesk.service.TicketService;
import com.shashank.helpdesk.web.ApiModels.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class DemoSeed {
    @Bean @ConditionalOnProperty(name="app.demo-seed",havingValue="true")
    CommandLineRunner loadDemo(UserRepository users,TicketRepository tickets,TicketService svc,PasswordEncoder password){return args->{
        AppUser agent=ensure(users,password,"agent","Avery Patel",Role.AGENT);
        AppUser second=ensure(users,password,"agent2","Robin Shah",Role.AGENT);
        ensure(users,password,"admin","Casey Morgan",Role.ADMIN);
        ensure(users,password,"requester","Jordan Lee",Role.REQUESTER);
        ensure(users,password,"requester2","Sam Taylor",Role.REQUESTER);
        if(tickets.count()!=0)return;
        long a=svc.create("requester",new CreateTicket("VPN disconnects during daily standup","VPN drops access to the internal wiki after a few minutes. The issue began after restarting the demo workstation.",Category.NETWORK,Priority.HIGH)).id();
        svc.assign("agent",a,new Assignment(agent.getId()));svc.transition("agent",a,new StatusChange(TicketStatus.IN_PROGRESS));svc.comment("agent",a,new NewComment("Investigating the connection logs and checking whether the issue is reproducible."));
        long b=svc.create("requester2",new CreateTicket("Access request for team documentation","Requesting access to the synthetic onboarding documentation collection for the new starter walkthrough.",Category.ACCESS,Priority.MEDIUM)).id();
        svc.assign("agent2",b,new Assignment(second.getId()));svc.transition("agent2",b,new StatusChange(TicketStatus.IN_PROGRESS));svc.transition("agent2",b,new StatusChange(TicketStatus.RESOLVED));svc.comment("requester2",b,new NewComment("Confirmed that the sample folder opens. Thank you."));svc.transition("agent2",b,new StatusChange(TicketStatus.CLOSED));
        long c=svc.create("requester",new CreateTicket("Cannot print from meeting room laptop","The demo printer stays offline even after choosing it in the print dialogue. Please check connectivity.",Category.HARDWARE,Priority.MEDIUM)).id();
        svc.assign("agent",c,new Assignment(agent.getId()));svc.transition("agent",c,new StatusChange(TicketStatus.IN_PROGRESS));svc.transition("agent",c,new StatusChange(TicketStatus.RESOLVED));
        svc.create("requester2",new CreateTicket("Password reset instructions needed","The sample account lockout flow needs clearer reset instructions for internal staff.",Category.ACCOUNT,Priority.LOW));
        svc.create("requester",new CreateTicket("Expense portal shows blank page","After navigating to the synthetic expense report page, the browser displays a blank panel. No actual financial records are involved.",Category.SOFTWARE,Priority.URGENT));
    };}
    private AppUser ensure(UserRepository users,PasswordEncoder password,String username,String name,Role role){return users.findByUsername(username).orElseGet(()->users.save(new AppUser(username,name,password.encode("DemoPass!2026"),role)));}
}
