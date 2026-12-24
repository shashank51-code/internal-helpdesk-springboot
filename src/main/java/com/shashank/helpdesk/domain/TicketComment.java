package com.shashank.helpdesk.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name="ticket_comments",indexes=@Index(name="ix_comment_ticket",columnList="ticket_id"))
public class TicketComment {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="ticket_id",nullable=false) private Ticket ticket;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="author_id",nullable=false) private AppUser author;
    @Column(nullable=false,length=1000) private String body;
    @Column(nullable=false) private Instant createdAt;
    protected TicketComment(){}
    public TicketComment(Ticket ticket,AppUser author,String body){this.ticket=ticket;this.author=author;this.body=body;this.createdAt=Instant.now();}
    public Long getId(){return id;} public AppUser getAuthor(){return author;} public String getBody(){return body;} public Instant getCreatedAt(){return createdAt;}
}
