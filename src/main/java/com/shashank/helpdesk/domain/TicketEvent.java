package com.shashank.helpdesk.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name="ticket_events",indexes=@Index(name="ix_event_ticket",columnList="ticket_id"))
public class TicketEvent {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="ticket_id",nullable=false) private Ticket ticket;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="actor_id",nullable=false) private AppUser actor;
    @Column(nullable=false,length=40) private String action;
    @Column(nullable=false,length=300) private String detail;
    @Column(nullable=false) private Instant createdAt;
    protected TicketEvent(){}
    public TicketEvent(Ticket ticket,AppUser actor,String action,String detail){this.ticket=ticket;this.actor=actor;this.action=action;this.detail=detail;this.createdAt=Instant.now();}
    public Long getId(){return id;} public AppUser getActor(){return actor;} public String getAction(){return action;} public String getDetail(){return detail;} public Instant getCreatedAt(){return createdAt;}
}
