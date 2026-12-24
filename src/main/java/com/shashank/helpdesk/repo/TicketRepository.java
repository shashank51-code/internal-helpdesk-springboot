package com.shashank.helpdesk.repo;
import com.shashank.helpdesk.domain.*;
import org.springframework.data.jpa.repository.*;
public interface TicketRepository extends JpaRepository<Ticket,Long>,JpaSpecificationExecutor<Ticket>{
    long countByStatus(TicketStatus status);
    long countByRequesterIdAndStatus(Long requesterId,TicketStatus status);
    long countByRequesterId(Long requesterId);
    long countByPriorityAndStatusNot(Priority priority,TicketStatus status);
    long countByRequesterIdAndPriorityAndStatusNot(Long requesterId,Priority priority,TicketStatus status);
    long countByAssigneeIsNullAndStatusNot(TicketStatus status);
    long countByRequesterIdAndAssigneeIsNullAndStatusNot(Long requesterId,TicketStatus status);
}
