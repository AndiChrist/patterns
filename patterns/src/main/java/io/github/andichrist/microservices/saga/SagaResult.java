package io.github.andichrist.microservices.saga;

import java.util.List;

/** Wie eine Saga ausgegangen ist. */
public sealed interface SagaResult {

  /** Alle Schritte sind gelungen. */
  record Completed() implements SagaResult { }

  /**
   * Ein Schritt ist gescheitert, alle vorher abgeschlossenen Schritte wurden in umgekehrter
   * Reihenfolge ausgeglichen. Das System ist wieder fachlich konsistent.
   */
  record Compensated(String failedStep, RuntimeException cause, List<String> compensatedSteps)
      implements SagaResult { }

  /**
   * Ein Schritt ist gescheitert, und beim Ausgleichen ist ebenfalls etwas schiefgegangen.
   * Das System ist inkonsistent — hier muss ein Mensch oder ein Wiederholungsmechanismus ran.
   */
  record CompensationFailed(String failedStep, RuntimeException cause, List<String> compensatedSteps,
                            String stuckStep, RuntimeException compensationError)
      implements SagaResult { }
}
