package io.github.andichrist.microservices.saga;

import io.github.andichrist.microservices.saga.SagaResult.Compensated;
import io.github.andichrist.microservices.saga.SagaResult.CompensationFailed;
import io.github.andichrist.microservices.saga.SagaResult.Completed;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Ein Saga-Orchestrator: führt die Schritte der Reihe nach aus und gleicht bei einem
 * Fehler alle bereits abgeschlossenen Schritte in umgekehrter Reihenfolge aus.
 *
 * <p>Scheitert eine Ausgleichsaktion, bricht der Orchestrator ab, statt mit den übrigen
 * weiterzumachen — spätere Ausgleiche könnten auf dem früheren aufbauen. In Produktion
 * würde er die Ausgleichsaktion stattdessen so lange wiederholen, bis sie gelingt
 * (Ausgleichsaktionen müssen deshalb idempotent sein), und seinen Fortschritt persistent
 * speichern, um nach einem Absturz weitermachen zu können.
 *
 * @param <D> die Daten, mit denen die Saga arbeitet
 */
public class Saga<D> {

  private final List<SagaStep<D>> steps;

  public Saga(List<SagaStep<D>> steps) {
    this.steps = List.copyOf(steps);
  }

  public SagaResult execute(D data) {
    Deque<SagaStep<D>> completed = new ArrayDeque<>();

    for (SagaStep<D> step : steps) {
      try {
        step.action().accept(data);
        completed.push(step);
      } catch (RuntimeException e) {
        return compensate(completed, step.name(), e, data);
      }
    }
    return new Completed();
  }

  private SagaResult compensate(Deque<SagaStep<D>> completed, String failedStep,
                                RuntimeException cause, D data) {
    List<String> compensated = new ArrayList<>();

    while (!completed.isEmpty()) {
      SagaStep<D> step = completed.pop();
      try {
        step.compensation().accept(data);
        compensated.add(step.name());
      } catch (RuntimeException e) {
        return new CompensationFailed(failedStep, cause, List.copyOf(compensated), step.name(), e);
      }
    }
    return new Compensated(failedStep, cause, List.copyOf(compensated));
  }
}
