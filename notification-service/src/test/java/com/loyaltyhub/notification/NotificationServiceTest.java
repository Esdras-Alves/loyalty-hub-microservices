package com.loyaltyhub.notification;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NotificationServiceTest {

    private final NotificationRepository repository = mock(NotificationRepository.class);
    private final NotificationService service = new NotificationService(repository);
    private final Notification notification =
            new Notification("event-1", "ana", NotificationType.POINTS_CREDITED, "t", "m");

    @Test
    void savesFirstNotificationForEvent() {
        service.send(notification);

        verify(repository).save(notification);
    }

    @Test
    void skipsAlreadySentEvent() {
        when(repository.existsBySourceEventId("event-1")).thenReturn(true);

        service.send(notification);

        verify(repository, never()).save(any());
    }

    @Test
    void toleratesConcurrentDuplicate() {
        when(repository.save(any())).thenThrow(new DuplicateKeyException("dup"));

        assertThatNoException().isThrownBy(() -> service.send(notification));
    }
}
