package com.shashank.helpdesk;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shashank.helpdesk.repo.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.*;
import java.util.Map;
import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:helpdesk;MODE=PostgreSQL;DB_CLOSE_DELAY=-1","spring.datasource.username=sa","spring.datasource.password=","spring.jpa.hibernate.ddl-auto=create-drop","app.demo-seed=true"})
@AutoConfigureMockMvc
class HelpdeskApiIntegrationTest {
    @Autowired MockMvc mvc; @Autowired ObjectMapper json; @Autowired UserRepository users;
    private SecurityMockMvcRequestPostProcessors.UserRequestPostProcessor agent(){return user("agent").roles("AGENT");}
    private SecurityMockMvcRequestPostProcessors.UserRequestPostProcessor requester(){return user("requester").roles("REQUESTER");}
    private SecurityMockMvcRequestPostProcessors.UserRequestPostProcessor other(){return user("requester2").roles("REQUESTER");}
    private String body(Object val)throws Exception{return json.writeValueAsString(val);}
    private Map<String,String> sample(String title){return Map.of("title",title,"description","Synthetic QA reproduction steps for a support request.","category","SOFTWARE","priority","MEDIUM");}
    private long create(String title)throws Exception{String output=mvc.perform(post("/api/tickets").with(requester()).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body(sample(title)))).andExpect(status().isCreated()).andExpect(header().exists("Location")).andExpect(jsonPath("$.status").value("OPEN")).andReturn().getResponse().getContentAsString();return json.readTree(output).get("id").asLong();}
    private long agentId(){return users.findByUsername("agent").orElseThrow().getId();}
    private long secondAgentId(){return users.findByUsername("agent2").orElseThrow().getId();}
    private ResultActions assign(long id,long who)throws Exception{return mvc.perform(patch("/api/tickets/{id}/assignment",id).with(agent()).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body(Map.of("assigneeId",who))));}
    private ResultActions move(long id,String status)throws Exception{return mvc.perform(patch("/api/tickets/{id}/status",id).with(agent()).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body(Map.of("status",status))));}
    @Test void csrfEndpointIssuesToken()throws Exception{mvc.perform(get("/api/csrf")).andExpect(status().isOk()).andExpect(jsonPath("$.token",not(emptyString())));}
    @Test void protectedEndpointRejectsGuest()throws Exception{mvc.perform(get("/api/tickets")).andExpect(status().isUnauthorized());}
    @Test void validCredentialsAuthenticate()throws Exception{mvc.perform(formLogin("/login").user("agent").password("DemoPass!2026")).andExpect(status().isNoContent()).andExpect(authenticated().withUsername("agent"));}
    @Test void sessionAndStaffExposeSafeDto()throws Exception{mvc.perform(get("/api/session").with(agent())).andExpect(status().isOk()).andExpect(jsonPath("$.role").value("AGENT")).andExpect(jsonPath("$.passwordHash").doesNotExist());mvc.perform(get("/api/staff").with(agent())).andExpect(status().isOk()).andExpect(jsonPath("$[*].username",hasItems("agent","agent2","admin"))).andExpect(jsonPath("$[*].passwordHash").isEmpty());mvc.perform(get("/api/staff").with(requester())).andExpect(status().isForbidden());}
    @Test void dashboardTotalsAreCoherent()throws Exception{String content=mvc.perform(get("/api/dashboard").with(agent())).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();JsonNode n=json.readTree(content);org.junit.jupiter.api.Assertions.assertEquals(n.get("total").asLong(),n.get("open").asLong()+n.get("inProgress").asLong()+n.get("resolved").asLong()+n.get("closed").asLong());org.junit.jupiter.api.Assertions.assertEquals(n.get("pending").asLong(),n.get("open").asLong()+n.get("inProgress").asLong());}
    @Test void createAndReadScopedTicket()throws Exception{long id=create("Synthetic create and read");mvc.perform(get("/api/tickets/{id}",id).with(requester())).andExpect(status().isOk()).andExpect(jsonPath("$.requester.username").value("requester")).andExpect(jsonPath("$.reference",startsWith("HD-")));mvc.perform(get("/api/tickets/{id}",id).with(other())).andExpect(status().isNotFound());}
    @Test void filterAndPaginateTickets()throws Exception{long id=create("Unique-filter-smoke-ticket");mvc.perform(get("/api/tickets").with(agent()).param("q",String.format("HD-%05d",id)).param("status","OPEN").param("size","10")).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.items[0].id").value(id));mvc.perform(get("/api/tickets").with(agent()).param("size","101")).andExpect(status().isBadRequest());}
    @Test void createValidationAndCsrfEnforced()throws Exception{mvc.perform(post("/api/tickets").with(requester()).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body(sample("x")))).andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.title").exists());mvc.perform(post("/api/tickets").with(requester()).contentType(MediaType.APPLICATION_JSON).content(body(sample("Valid but missing CSRF")))).andExpect(status().isForbidden());}
    @Test void assignAndReassignAndRejectRequester()throws Exception{long id=create("Assign and reassign synthetic ticket");assign(id,agentId()).andExpect(status().isOk()).andExpect(jsonPath("$.assignee.id").value(agentId()));assign(id,secondAgentId()).andExpect(status().isOk()).andExpect(jsonPath("$.assignee.id").value(secondAgentId()));assign(id,users.findByUsername("requester2").orElseThrow().getId()).andExpect(status().isBadRequest());mvc.perform(patch("/api/tickets/{id}/assignment",id).with(requester()).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body(Map.of("assigneeId",agentId())))).andExpect(status().isForbidden());}
    @Test void lifecycleRejectsSkippingAndClosedMutation()throws Exception{long id=create("Lifecycle test ticket");move(id,"RESOLVED").andExpect(status().isConflict());move(id,"IN_PROGRESS").andExpect(status().isConflict());assign(id,agentId()).andExpect(status().isOk());move(id,"IN_PROGRESS").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("IN_PROGRESS"));move(id,"RESOLVED").andExpect(status().isOk()).andExpect(jsonPath("$.resolvedAt").isString());move(id,"IN_PROGRESS").andExpect(status().isOk()).andExpect(jsonPath("$.resolvedAt").isEmpty());move(id,"RESOLVED").andExpect(status().isOk());move(id,"CLOSED").andExpect(status().isOk()).andExpect(jsonPath("$.closedAt").isString());move(id,"OPEN").andExpect(status().isConflict());assign(id,secondAgentId()).andExpect(status().isConflict());}
    @Test void priorityModificationIsAudited()throws Exception{long id=create("Priority test ticket");mvc.perform(patch("/api/tickets/{id}/priority",id).with(agent()).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body(Map.of("priority","URGENT")))).andExpect(status().isOk()).andExpect(jsonPath("$.priority").value("URGENT"));mvc.perform(get("/api/tickets/{id}/history",id).with(agent())).andExpect(status().isOk()).andExpect(jsonPath("$[*].action",hasItems("CREATED","PRIORITY_CHANGED")));}
    @Test void commentAndHistoryPersistWithOwnerRestriction()throws Exception{long id=create("Conversation test ticket");mvc.perform(post("/api/tickets/{id}/comments",id).with(requester()).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body(Map.of("body","Synthetic status update")))).andExpect(status().isCreated()).andExpect(jsonPath("$.author.username").value("requester"));mvc.perform(get("/api/tickets/{id}/comments",id).with(agent())).andExpect(status().isOk()).andExpect(jsonPath("$[0].body").value("Synthetic status update"));mvc.perform(get("/api/tickets/{id}/history",id).with(agent())).andExpect(status().isOk()).andExpect(jsonPath("$[*].action",hasItems("CREATED","COMMENTED")));mvc.perform(get("/api/tickets/{id}/comments",id).with(other())).andExpect(status().isNotFound());mvc.perform(get("/api/tickets/{id}/history",id).with(other())).andExpect(status().isNotFound());mvc.perform(post("/api/tickets/{id}/comments",id).with(requester()).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body(Map.of("body","   ")))).andExpect(status().isBadRequest());}
    @Test void healthAndUiAvailable()throws Exception{mvc.perform(get("/actuator/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));mvc.perform(get("/")).andExpect(status().isOk());mvc.perform(get("/index.html")).andExpect(status().isOk()).andExpect(content().string(containsString("DeskFlow")));}

    private ResultActions signup(Map<String,String> input)throws Exception{return mvc.perform(post("/api/signup").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body(input)));}
    @Test void signupCreatesOnlyRequesterAndAuthenticates()throws Exception{
        String name="signup_case";String pass="SignupDemo123";
        signup(Map.of("username",name,"displayName","Signup Example","password",pass)).andExpect(status().isCreated()).andExpect(jsonPath("$.role").value("REQUESTER")).andExpect(jsonPath("$.passwordHash").doesNotExist());
        var stored=users.findByUsername(name).orElseThrow();org.junit.jupiter.api.Assertions.assertNotEquals(pass,stored.getPasswordHash());
        var login=mvc.perform(formLogin("/login").user(name).password(pass)).andExpect(status().isNoContent()).andExpect(authenticated().withUsername(name)).andReturn();
        var session=(org.springframework.mock.web.MockHttpSession)login.getRequest().getSession(false);
        mvc.perform(get("/api/dashboard").session(session)).andExpect(status().isOk()).andExpect(jsonPath("$.total").value(0));
        mvc.perform(get("/api/staff").session(session)).andExpect(status().isForbidden());
        long existing=create("Existing requester isolation test");
        mvc.perform(get("/api/tickets/{id}",existing).session(session)).andExpect(status().isNotFound());
        mvc.perform(post("/logout").session(session).with(csrf())).andExpect(status().isNoContent());
    }
    @Test void signupRejectsDuplicateCaseVariants()throws Exception{
        signup(Map.of("username","AGENT","displayName","Duplicate","password","SignupDemo123")).andExpect(status().isConflict());
    }
    @Test void signupRejectsInvalidFieldsAndMissingCsrf()throws Exception{
        signup(Map.of("username","x!","displayName","A","password","abc")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.username").exists());
        signup(Map.of("username","bad_password","displayName","Valid Name","password","onlyletters")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/signup").contentType(MediaType.APPLICATION_JSON).content(body(Map.of("username","no_csrf","displayName","Valid Name","password","SignupDemo123")))).andExpect(status().isForbidden());
    }
    @Test void signupRejectsRoleEscalation()throws Exception{
        signup(Map.of("username","escalation_user","displayName","Privilege Test","password","SignupDemo123","role","ADMIN")).andExpect(status().isBadRequest());
        org.junit.jupiter.api.Assertions.assertTrue(users.findByUsername("escalation_user").isEmpty());
    }
}
