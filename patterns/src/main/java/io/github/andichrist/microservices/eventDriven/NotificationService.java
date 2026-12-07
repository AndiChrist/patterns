package io.github.andichrist.microservices.eventDriven;

import io.github.andichrist.microservices.eventDriven.ShopEvent.OrderApproved;
import io.github.andichrist.microservices.eventDriven.ShopEvent.OrderRejected;

import java.util.ArrayList;
import java.util.List;

/**
 * Benachrichtigungsdienst — nachträglich angeschlossen.
 *
 * <p>Er ist nicht Teil des Bestellablaufs, sondern hört nur mit. Kein anderer Dienst musste
 * für ihn geändert werden; das ist der Kern ereignisgesteuerter Architektur.
 */
public class NotificationService {

  private final List<String> sent = new ArrayList<>();

  public NotificationService(EventBus<ShopEvent> bus) {
    bus.subscribe(OrderApproved.class, e -> sent.add(
        "An %s: Bestellung %s ist bestätigt".formatted(e.order().customer(), e.order().orderId())));
    bus.subscribe(OrderRejected.class, e -> sent.add(
        "An %s: Bestellung %s ist leider abgelehnt (%s)"
            .formatted(e.order().customer(), e.order().orderId(), e.reason())));
  }

  public List<String> sentMessages() {
    return List.copyOf(sent);
  }
}
