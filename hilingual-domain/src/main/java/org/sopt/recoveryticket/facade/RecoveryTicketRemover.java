package org.sopt.recoveryticket.facade;

import lombok.RequiredArgsConstructor;
import org.sopt.recoveryticket.repository.RecoveryTicketRepository;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

@Component
@RequiredArgsConstructor
public class RecoveryTicketRemover {
    private final RecoveryTicketRepository recoveryTicketRepository;

    public void deleteUsedTicket(final Long userId, final LocalDate writtenDate) {
        recoveryTicketRepository.deleteByUserIdAndWrittenDateAndIsUsedTrue(userId, writtenDate);
    }
}
