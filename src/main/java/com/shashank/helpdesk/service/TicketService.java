package com.shashank.helpdesk.service;

import com.shashank.helpdesk.domain.*;
import com.shashank.helpdesk.repo.*;
import com.shashank.helpdesk.web.ApiException;
import com.shashank.helpdesk.web.ApiModels.*;
import jakarta.persistence.criteria.JoinType;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service
public class TicketService {
    private final TicketRepository tickets; private final UserRepository users;
    private final CommentRepository comments; private final EventRepository events;
    public TicketService(TicketRepository tickets,UserRepository users,CommentRepository comments,EventRepository events){
        this.tickets=tickets;this.users=users;this.comments=comments;this.events=events;
    }
    @Transactional(readOnly=true)
    public UserView session(String username){return userView(actor(username));}
    @Transactional(readOnly=true)
    public List<UserView> staff(String username){requireStaff(actor(username));return users.findByRoleInOrderByDisplayNameAsc(List.of(Role.AGENT,Role.ADMIN)).stream().map(TicketService::userView).toList();}
    @Transactional
    public TicketView create(String username,CreateTicket input){
        AppUser actor=actor(username);String title=input.title().strip(),description=input.description().strip();
        if(title.length()<5 || description.length()<10) throw new ApiException(HttpStatus.BAD_REQUEST,"Title needs at least 5 and description at least 10 non-space characters.");
        Ticket ticket=tickets.save(new Ticket(title,description,input.category(),input.priority(),actor));
        event(ticket,actor,"CREATED","Ticket opened");return view(ticket);
    }
    @Transactional(readOnly=true)
    public PageView<TicketView> list(String username,String query,TicketStatus status,Priority priority,Category category,Long assigneeId,boolean unassigned,int page,int size){
        if(page<0 || page>10000 || size<1 || size>100) throw new ApiException(HttpStatus.BAD_REQUEST,"Page must be 0–10000 and size 1–100.");
        if(query!=null && query.length()>120) throw new ApiException(HttpStatus.BAD_REQUEST,"Search is limited to 120 characters.");
        if(assigneeId!=null && unassigned) throw new ApiException(HttpStatus.BAD_REQUEST,"Choose either an assignee or unassigned.");
        AppUser actor=actor(username);
        Specification<Ticket> spec=scope(actor);
        if(status!=null) spec=spec.and((root,q,cb)->cb.equal(root.get("status"),status));
        if(priority!=null) spec=spec.and((root,q,cb)->cb.equal(root.get("priority"),priority));
        if(category!=null) spec=spec.and((root,q,cb)->cb.equal(root.get("category"),category));
        if(assigneeId!=null) spec=spec.and((root,q,cb)->cb.equal(root.join("assignee",JoinType.LEFT).get("id"),assigneeId));
        if(unassigned) spec=spec.and((root,q,cb)->cb.isNull(root.get("assignee")));
        if(query!=null && !query.isBlank()){
            String value=query.strip().toLowerCase(Locale.ROOT);
            String escaped=value.replace("\\","\\\\").replace("%","\\%").replace("_","\\_");
            String pattern="%"+escaped+"%";
            Long parsedId=parseTicketId(value);
            spec=spec.and((root,q,cb)-> {
                var title=cb.like(cb.lower(root.get("title")),pattern,'\\');
                var desc=cb.like(cb.lower(root.get("description")),pattern,'\\');
                if(parsedId!=null) return cb.or(title,desc,cb.equal(root.get("id"),parsedId));
                return cb.or(title,desc);
            });
        }
        Page<Ticket> result=tickets.findAll(spec,PageRequest.of(page,size,Sort.by(Sort.Order.desc("updatedAt"),Sort.Order.desc("id"))));
        return new PageView<>(result.stream().map(TicketService::view).toList(),page,size,result.getTotalElements(),result.getTotalPages());
    }
    private Long parseTicketId(String q){if(!q.matches("(?:hd-)?[0-9]+"))return null;try{return Long.parseLong(q.replaceFirst("^hd-",""));}catch(NumberFormatException e){return null;}}
    @Transactional(readOnly=true)
    public TicketView get(String username,Long id){return view(visible(actor(username),id));}
    @Transactional(readOnly=true)
    public Dashboard dashboard(String username){
        AppUser a=actor(username);boolean requester=a.getRole()==Role.REQUESTER;long id=a.getId();
        long open=count(a,TicketStatus.OPEN),progress=count(a,TicketStatus.IN_PROGRESS),resolved=count(a,TicketStatus.RESOLVED),closed=count(a,TicketStatus.CLOSED);
        long total=requester?tickets.countByRequesterId(id):tickets.count();
        long urgent=requester?tickets.countByRequesterIdAndPriorityAndStatusNot(id,Priority.URGENT,TicketStatus.CLOSED):tickets.countByPriorityAndStatusNot(Priority.URGENT,TicketStatus.CLOSED);
        long unassigned=requester?tickets.countByRequesterIdAndAssigneeIsNullAndStatusNot(id,TicketStatus.CLOSED):tickets.countByAssigneeIsNullAndStatusNot(TicketStatus.CLOSED);
        var recent=tickets.findAll(scope(a),PageRequest.of(0,5,Sort.by(Sort.Order.desc("updatedAt"),Sort.Order.desc("id")))).stream().map(TicketService::view).toList();
        return new Dashboard(total,open,progress,resolved,closed,open+progress,urgent,unassigned,recent);
    }
    @Transactional
    public TicketView assign(String username,Long id,Assignment input){
        AppUser a=actor(username);requireStaff(a);Ticket t=visible(a,id);editable(t);
        AppUser assignee=users.findById(input.assigneeId()).orElseThrow(()->new ApiException(HttpStatus.BAD_REQUEST,"Assignee not found."));
        if(assignee.getRole()==Role.REQUESTER)throw new ApiException(HttpStatus.BAD_REQUEST,"Assignee must be a support agent or admin.");
        if(t.getAssignee()!=null&&Objects.equals(t.getAssignee().getId(),assignee.getId())) return view(t);
        String old=t.getAssignee()==null?"Unassigned":t.getAssignee().getDisplayName();
        t.assign(assignee);event(t,a,"ASSIGNED",old+" → "+assignee.getDisplayName());tickets.flush();return view(t);
    }
    @Transactional
    public TicketView transition(String username,Long id,StatusChange input){
        AppUser a=actor(username);requireStaff(a);Ticket t=visible(a,id);TicketStatus from=t.getStatus(),to=input.status();
        if(from==to)return view(t);
        boolean allowed=switch(from){case OPEN->to==TicketStatus.IN_PROGRESS;case IN_PROGRESS->to==TicketStatus.RESOLVED;case RESOLVED->to==TicketStatus.CLOSED||to==TicketStatus.IN_PROGRESS;case CLOSED->false;};
        if(!allowed) throw new ApiException(HttpStatus.CONFLICT,"Invalid lifecycle transition: "+from+" → "+to+".");
        if(t.getAssignee()==null) throw new ApiException(HttpStatus.CONFLICT,"Assign a support agent before changing status.");
        t.changeStatus(to);event(t,a,"STATUS_CHANGED",from+" → "+to);tickets.flush();return view(t);
    }
    @Transactional
    public TicketView changePriority(String username,Long id,PriorityChange input){
        AppUser a=actor(username);requireStaff(a);Ticket t=visible(a,id);editable(t);
        Priority old=t.getPriority();if(old==input.priority())return view(t);
        t.setPriority(input.priority());event(t,a,"PRIORITY_CHANGED",old+" → "+input.priority());tickets.flush();return view(t);
    }
    @Transactional(readOnly=true)
    public List<CommentView> comments(String username,Long id,int page,int size){
        visible(actor(username),id);return comments.findByTicketIdOrderByCreatedAtDescIdDesc(id,boundedPage(page,size)).stream().map(TicketService::commentView).toList();
    }
    @Transactional
    public CommentView comment(String username,Long id,NewComment input){
        AppUser a=actor(username);Ticket t=visible(a,id);editable(t);
        String body=input.body().strip();if(body.isBlank())throw new ApiException(HttpStatus.BAD_REQUEST,"Comment cannot be blank.");
        TicketComment c=comments.save(new TicketComment(t,a,body));t.touch();event(t,a,"COMMENTED","Comment added");return commentView(c);
    }
    @Transactional(readOnly=true)
    public List<EventView> history(String username,Long id,int page,int size){
        visible(actor(username),id);return events.findByTicketIdOrderByCreatedAtDescIdDesc(id,boundedPage(page,size)).stream().map(e->new EventView(e.getId(),userView(e.getActor()),e.getAction(),e.getDetail(),e.getCreatedAt())).toList();
    }
    private PageRequest boundedPage(int page,int size){if(page<0||page>10000||size<1||size>100)throw new ApiException(HttpStatus.BAD_REQUEST,"Page must be 0–10000 and size 1–100.");return PageRequest.of(page,size);}
    private AppUser actor(String username){return users.findByUsername(username).orElseThrow(()->new ApiException(HttpStatus.UNAUTHORIZED,"Session user not found."));}
    private void requireStaff(AppUser a){if(a.getRole()==Role.REQUESTER)throw new ApiException(HttpStatus.FORBIDDEN,"Support staff only.");}
    private Ticket visible(AppUser a,Long id){Ticket t=tickets.findById(id).orElseThrow(()->new ApiException(HttpStatus.NOT_FOUND,"Ticket not found."));if(a.getRole()==Role.REQUESTER&&!Objects.equals(t.getRequester().getId(),a.getId()))throw new ApiException(HttpStatus.NOT_FOUND,"Ticket not found.");return t;}
    private void editable(Ticket t){if(t.getStatus()==TicketStatus.CLOSED)throw new ApiException(HttpStatus.CONFLICT,"Closed tickets are read-only.");}
    private Specification<Ticket> scope(AppUser a){return (root,q,cb)->a.getRole()==Role.REQUESTER?cb.equal(root.get("requester").get("id"),a.getId()):cb.conjunction();}
    private long count(AppUser a,TicketStatus status){return a.getRole()==Role.REQUESTER?tickets.countByRequesterIdAndStatus(a.getId(),status):tickets.countByStatus(status);}
    private void event(Ticket t,AppUser a,String action,String detail){events.save(new TicketEvent(t,a,action,detail));}
    public static UserView userView(AppUser u){return u==null?null:new UserView(u.getId(),u.getUsername(),u.getDisplayName(),u.getRole());}
    public static TicketView view(Ticket t){return new TicketView(t.getId(),String.format(Locale.ROOT,"HD-%05d",t.getId()),t.getTitle(),t.getDescription(),t.getCategory(),t.getPriority(),t.getStatus(),userView(t.getRequester()),userView(t.getAssignee()),t.getCreatedAt(),t.getUpdatedAt(),t.getResolvedAt(),t.getClosedAt(),t.getVersion());}
    private static CommentView commentView(TicketComment c){return new CommentView(c.getId(),userView(c.getAuthor()),c.getBody(),c.getCreatedAt());}
}
