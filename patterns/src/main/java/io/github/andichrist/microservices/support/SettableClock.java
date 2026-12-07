package io.github.andichrist.microservices.support;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

/**
 * Eine Uhr, die nur weiterläuft, wenn man sie vorstellt.
 *
 * <p>Für zeitabhängige Muster (Circuit Breaker, Heartbeats in der Service Discovery):
 * Beispiele und Tests stellen die Zeit gezielt vor, statt mit {@code Thread.sleep} zu warten.
 */
public final class SettableClock extends Clock {

  private Instant now;

  public SettableClock(Instant start) {
    this.now = start;
  }

  public void advance(Duration duration) {
    now = now.plus(duration);
  }

  @Override
  public Instant instant() {
    return now;
  }

  @Override
  public ZoneId getZone() {
    return ZoneId.of("UTC");
  }

  @Override
  public Clock withZone(ZoneId zone) {
    return this;
  }
}
