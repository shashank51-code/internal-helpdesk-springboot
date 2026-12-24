package com.shashank.helpdesk.repo;
import com.shashank.helpdesk.domain.TicketEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Pageable;
import java.util.List;
public interface EventRepository extends JpaRepository<TicketEvent,Long> {
    List<TicketEvent> findByTicketIdOrderByCreatedAtDescIdDesc(Long ticketId,Pageable pageable);
}
