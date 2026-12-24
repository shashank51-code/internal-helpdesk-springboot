package com.shashank.helpdesk.web;

import com.shashank.helpdesk.domain.*;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;

public final class ApiModels {
    private ApiModels(){}
    public record Signup(@NotBlank @Pattern(regexp="[A-Za-z0-9_][A-Za-z0-9_.-]{2,39}") String username,
                         @NotBlank @Size(min=2,max=80) String displayName,
                         @NotBlank @Size(min=8,max=72) String password,
                         @Null(message="Public signup can only create requester accounts") String role) {}
    public record CreateTicket(@NotBlank @Size(min=5,max=120) String title,
                               @NotBlank @Size(min=10,max=2000) String description,
                               @NotNull Category category,@NotNull Priority priority) {}
    public record Assignment(@NotNull @Positive Long assigneeId) {}
    public record StatusChange(@NotNull TicketStatus status) {}
    public record PriorityChange(@NotNull Priority priority) {}
    public record NewComment(@NotBlank @Size(max=1000) String body) {}
    public record UserView(Long id,String username,String displayName,Role role) {}
    public record TicketView(Long id,String reference,String title,String description,Category category,Priority priority,
                             TicketStatus status,UserView requester,UserView assignee,Instant createdAt,Instant updatedAt,
                             Instant resolvedAt,Instant closedAt,long version) {}
    public record CommentView(Long id,UserView author,String body,Instant createdAt) {}
    public record EventView(Long id,UserView actor,String action,String detail,Instant createdAt) {}
    public record PageView<T>(List<T> items,int page,int size,long totalElements,int totalPages) {}
    public record Dashboard(long total,long open,long inProgress,long resolved,long closed,long pending,long urgent,long unassigned,
                            List<TicketView> recent) {}
}
