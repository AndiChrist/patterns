package io.github.andichrist.microservices.saga;

import io.github.andichrist.microservices.saga.SagaResult.Compensated;
import io.github.andichrist.microservices.saga.SagaResult.CompensationFailed;
import io.github.andichrist.microservices.saga.SagaResult.Completed;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;

/*
 Prüft die Mechanik des Orchestrators unabhängig von einer Fachdomäne. Die Schritte
 schreiben nur in ein Protokoll; so ist die Reihenfolge von Aktionen und Ausgleichen
 direkt ablesbar.
 */
class SagaTest {

  private final List<String> journal = new ArrayList<>();

  @Test
  void alle_schritte_gelingen_in_reihenfolge_ohne_ausgleich() {
    var saga = new Saga<>(List.of(step("A"), step("B"), step("C")));

    var result = saga.execute(null);

    assertInstanceOf(Completed.class, result);
    assertEquals(List.of("A", "B", "C"), journal);
  }

  @Test
  void bei_fehler_werden_die_erledigten_schritte_rueckwaerts_ausgeglichen() {
    var failure = new IllegalStateException("C kaputt");
    var saga = new Saga<>(List.of(step("A"), step("B"), failingStep("C", failure), step("D")));

    var result = assertInstanceOf(Compensated.class, saga.execute(null));

    assertEquals(List.of("A", "B", "undo B", "undo A"), journal);
    assertEquals("C", result.failedStep());
    assertSame(failure, result.cause());
    assertEquals(List.of("B", "A"), result.compensatedSteps());
  }

  @Test
  void der_gescheiterte_schritt_selbst_wird_nicht_ausgeglichen() {
    var saga = new Saga<>(List.of(failingStep("A", new IllegalStateException())));

    var result = assertInstanceOf(Compensated.class, saga.execute(null));

    assertEquals(List.of(), journal);
    assertEquals(List.of(), result.compensatedSteps());
  }

  @Test
  void scheiternder_ausgleich_bricht_ab_und_meldet_den_haengenden_schritt() {
    var compensationError = new IllegalStateException("Erstattung nicht möglich");
    var saga = new Saga<>(List.of(
        step("A"),
        new SagaStep<Void>("B", _ -> journal.add("B"), _ -> { throw compensationError; }),
        step("C"),
        failingStep("D", new IllegalStateException("D kaputt"))));

    var result = assertInstanceOf(CompensationFailed.class, saga.execute(null));

    assertEquals(List.of("A", "B", "C", "undo C"), journal, "A darf nicht mehr ausgeglichen werden");
    assertEquals("D", result.failedStep());
    assertEquals(List.of("C"), result.compensatedSteps());
    assertEquals("B", result.stuckStep());
    assertSame(compensationError, result.compensationError());
  }

  @Test
  void schritt_ohne_ausgleich_wird_beim_rueckwaertslauf_uebersprungen() {
    var saga = new Saga<>(List.of(
        step("A"),
        SagaStep.<Void>withoutCompensation("B", _ -> journal.add("B")),
        failingStep("C", new IllegalStateException())));

    var result = assertInstanceOf(Compensated.class, saga.execute(null));

    assertEquals(List.of("A", "B", "undo A"), journal);
    assertEquals(List.of("B", "A"), result.compensatedSteps());
  }

  private SagaStep<Void> step(String name) {
    return new SagaStep<>(name, _ -> journal.add(name), _ -> journal.add("undo " + name));
  }

  private SagaStep<Void> failingStep(String name, RuntimeException failure) {
    return new SagaStep<>(name, _ -> { throw failure; }, _ -> journal.add("undo " + name));
  }
}
