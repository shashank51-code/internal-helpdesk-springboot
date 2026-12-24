package com.shashank.helpdesk.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name="tickets",indexes={@Index(name="ix_ticket_status",columnList="status"),@Index(name="ix_ticket_requester",columnList="requester_id"),@Index(name="ix_ticket_assignee",columnList="assignee_id"),@Index(name="ix_ticket_updated",columnList="updated_at")})
public class Ticket {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Version private long version;
    @Column(nullable=false,length=120) private String title;
    @Column(nullable=false,length=2000) private String description;
    @Enumerated(EnumType.STRING) @Column(nullable=false,length=20) private Category category;
    @Enumerated(EnumType.STRING) @Column(nullable=false,length=20) private Priority priority;
    @Enumerated(EnumType.STRING) @Column(nullable=false,length=24) private TicketStatus status = TicketStatus.OPEN;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="requester_id",nullable=false) private AppUser requester;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="assignee_id") private AppUser assignee;
    @Column(name="created_at",nullable=false,updatable=false) private Instant createdAt;
    @Column(name="updated_at",nullable=false) private Instant updatedAt;
    private Instant resolvedAt;
    private Instant closedAt;
    protected Ticket() {}
    public Ticket(String title,String description,Category category,Priority priority,AppUser requester){
        this.title=title;this.description=description;this.category=category;this.priority=priority;this.requester=requester;
        createdAt=Instant.now();updatedAt=createdAt;
    }
    public void assign(AppUser user) {this.assignee=user; touch();}
    public void setPriority(Priority priority){this.priority=priority;touch();}
    public void changeStatus(TicketStatus status){
        this.status=status;touch();
        if(status==TicketStatus.RESOLVED) resolvedAt=updatedAt;
        if(status==TicketStatus.CLOSED) closedAt=updatedAt;
        if(status==TicketStatus.OPEN || status==TicketStatus.IN_PROGRESS){resolvedAt=null;closedAt=null;}
    }
    public void touch(){updatedAt=Instant.now();}
    public Long getId(){return id;} public long getVersion(){return version;}
    public String getTitle(){return title;} public String getDescription(){return description;}
    public Category getCategory(){return category;} public Priority getPriority(){return priority;}
    public TicketStatus getStatus(){return status;} public AppUser getRequester(){return requester;}
    public AppUser getAssignee(){return assignee;} public Instant getCreatedAt(){return createdAt;}
    public Instant getUpdatedAt(){return updatedAt;} public Instant getResolvedAt(){return resolvedAt;} public Instant getClosedAt(){return closedAt;}
}
