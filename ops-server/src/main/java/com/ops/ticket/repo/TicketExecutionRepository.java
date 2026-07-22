package com.ops.ticket.repo;

import com.ops.ticket.model.TicketExecution;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TicketExecutionRepository extends JpaRepository<TicketExecution, String> {
    List<TicketExecution> findByTicketIdOrderByAttemptAsc(String ticketId);
    Optional<TicketExecution> findByIdempotencyKey(String idempotencyKey);
}
