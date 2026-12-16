package com.cybnexis.service.event;

import com.cybnexis.service.alert.AlertRepository;
import com.cybnexis.service.config.CybnexisProperties;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.time.Instant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EventProcessingDispatcherTest {

    @Test
    void staleClaimDoesNotProcessOrRetryTheEvent() {
        EventRepository eventRepository = mock(EventRepository.class);
        when(eventRepository.claim(anyLong(), any(Instant.class), any(Instant.class)))
                .thenReturn(true);
        when(eventRepository.findCorrelationKey(17L)).thenReturn("deployment|source");
        when(eventRepository.ownsClaim(eq(17L), any(Instant.class))).thenReturn(false);

        PlatformTransactionManager transactionManager =
                mock(PlatformTransactionManager.class);
        when(transactionManager.getTransaction(any(TransactionDefinition.class)))
                .thenReturn(new SimpleTransactionStatus());

        EventProcessingDispatcher dispatcher = new EventProcessingDispatcher(
                eventRepository,
                mock(AlertRepository.class),
                mock(DetectionRule.class),
                new CybnexisProperties(),
                new SimpleMeterRegistry(),
                transactionManager);
        try {
            dispatcher.process(17L);
        } finally {
            dispatcher.shutdown();
        }

        verify(eventRepository).ownsClaim(eq(17L), any(Instant.class));
        verify(eventRepository, never()).markProcessed(anyLong(), any(Instant.class));
        verify(eventRepository, never()).markRetry(
                anyLong(), any(), any(Instant.class), any(Integer.class),
                any(Instant.class));
    }
}
