package com.shashank.helpdesk.repo;
import com.shashank.helpdesk.domain.TicketComment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Pageable;
import java.util.List;
public interface CommentRepository extends JpaRepository<TicketComment,Long>{
    List<TicketComment> findByTicketIdOrderByCreatedAtDescIdDesc(Long ticketId,Pageable pageable);
    long countByTicketId(Long ticketId);
}
