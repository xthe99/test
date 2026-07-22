package com.ops.ticket.repo;

import com.ops.ticket.model.ChangeTicket;
import com.ops.ticket.model.ChangeType;
import com.ops.ticket.model.TicketState;
import com.ops.common.EnvType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ChangeTicketRepository extends JpaRepository<ChangeTicket, String> {
    List<ChangeTicket> findByStateIn(List<TicketState> states);
    List<ChangeTicket> findByServiceIdOrderByCreatedAtDesc(String serviceId);
    List<ChangeTicket> findByChangeTypeOrderByCreatedAtDesc(ChangeType type);
    Optional<ChangeTicket> findByTicketNo(String ticketNo);
    long countByServiceIdAndEnvAndChangeTypeAndStateIn(String serviceId, EnvType env, ChangeType type, List<TicketState> states);
    long countByState(TicketState state);
}
