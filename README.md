# Entwurfsmuster
Eine kleine Sammlung von Entwurfsmustern, für meinen Hausgebrauch.

## Erzeugungsmuster (creational patterns)

- ⭐️ [Abstrake Fabrik (Abstract factory)](patterns/src/main/java/io/github/andichrist/creational/abstractFactory)
- ⭐️ [Erbauer (Builder)](patterns/src/main/java/io/github/andichrist/creational/builder)
- ⭐️ [Fabrikmethode (Factory method)](patterns/src/main/java/io/github/andichrist/creational/factory)
- ⭐️ [Prototyp (Prototype)](patterns/src/main/java/io/github/andichrist/creational/prototype)
- ⭐️ [Singleton (Singleton)](patterns/src/main/java/io/github/andichrist/creational/singleton)
- [Multiton](patterns/src/main/java/io/github/andichrist/creational/multiton)

## Strukturmuster (structural design patterns)

- ⭐️ [Objektadapter (Adapter)](patterns/src/main/java/io/github/andichrist/structural/adapter)
- ⭐️ [Klassenadapter (Adapter)](patterns/src/main/java/io/github/andichrist/structural/adapter2)
- [Adapter via EventHandler (reflektiver Proxy)](patterns/src/main/java/io/github/andichrist/structural/adapter3)
- ⭐️ [Brücke (Bridge pattern)](patterns/src/main/java/io/github/andichrist/structural/bridge)
- ⭐️ [Dekorierer (Decorator)](patterns/src/main/java/io/github/andichrist/structural/decorator)
- ⭐️ [Fassade (Facade)](patterns/src/main/java/io/github/andichrist/structural/facade)
- ⭐️ [Fliegengewicht (Flyweight)](patterns/src/main/java/io/github/andichrist/structural/flyweight)
- ⭐️ [Kompositum (Composite oder Whole-Part)](patterns/src/main/java/io/github/andichrist/structural/composite)
- ⭐️ [Stellvertreter (Proxy)](patterns/src/main/java/io/github/andichrist/structural/proxy)
- [Container](patterns/src/main/java/io/github/andichrist/structural/container)

## Verhaltensmuster (behavioral design patterns)

- ⭐️ [Befehl (Command)](patterns/src/main/java/io/github/andichrist/behavioral/command)
- ⭐️ [Beobachter (Observer)](patterns/src/main/java/io/github/andichrist/behavioral/observer)
- ⭐️ [Besucher (Visitor)](patterns/src/main/java/io/github/andichrist/behavioral/visitor)
- ⭐️ [Interpreter](patterns/src/main/java/io/github/andichrist/behavioral/interpreter)
- ⭐️ [Iterator](patterns/src/main/java/io/github/andichrist/behavioral/iterator)
- ⭐️ [Memento](patterns/src/main/java/io/github/andichrist/behavioral/memento)
- ⭐️ [Schablonenmethode (Template method)](patterns/src/main/java/io/github/andichrist/behavioral/templateMethod)
- ⭐️ [Strategie (Strategy)](patterns/src/main/java/io/github/andichrist/behavioral/strategy)
- ⭐️ [Vermittler (Mediator)](patterns/src/main/java/io/github/andichrist/behavioral/mediator)
- ⭐️ [Zustand (State)](patterns/src/main/java/io/github/andichrist/behavioral/state)
- ⭐️ [Zuständigkeitskette (Chain of responsibility)](patterns/src/main/java/io/github/andichrist/behavioral/chainOfResponsibility)
- ⚙️ [State/Event](patterns/src/main/java/io/github/andichrist/behavioral/stateEvent)
- ⚙️ [Consequences](patterns/src/main/java/io/github/andichrist/behavioral/consequences)
- ⚙️ [Accumulator](patterns/src/main/java/io/github/andichrist/behavioral/accumulator)
- ⚙️ [MapReduce](patterns/src/main/java/io/github/andichrist/behavioral/mapReduce)
- ⚙️ [Reduce/Combine](patterns/src/main/java/io/github/andichrist/behavioral/reduceCombine)
- ⚙️ [Interceptor](patterns/src/main/java/io/github/andichrist/behavioral/interceptor)
- ⚙️ [Nullobjekt](patterns/src/main/java/io/github/andichrist/behavioral/nullObject)
- ⚙️ [Rekursive Erweiterung](patterns/src/main/java/io/github/andichrist/behavioral/recursiveExpansion)
- ⚙️ [Software Pipelining](patterns/src/main/java/io/github/andichrist/behavioral/softwarePipelining)
- [ForkJoin](patterns/src/main/java/io/github/andichrist/behavioral/forkJoin) 

## Objektrelationale Abbildung (object-relational mapping, ORM)

- 🛟 [Lazy Loading](patterns/src/main/java/io/github/andichrist/objectRelationalMapping/lazyLoading)
- 🛟 [Datentransferobjekt (Data Transfer Object, DTO)](patterns/src/main/java/io/github/andichrist/objectRelationalMapping/dataTransferObject)
- 🛟 [Active Record](patterns/src/main/java/io/github/andichrist/objectRelationalMapping/activeRecord)
- 🛟 [Unit of Work](patterns/src/main/java/io/github/andichrist/objectRelationalMapping/unitOfWork)
- 🛟 [Table Data Gateway](patterns/src/main/java/io/github/andichrist/objectRelationalMapping/tableDataGateway)
- 🛟 [Row Data Gateway](patterns/src/main/java/io/github/andichrist/objectRelationalMapping/rowDataGateway)
- 🛟 [Identity Map](patterns/src/main/java/io/github/andichrist/objectRelationalMapping/identityMap)
- 🛟 [Identity Field](patterns/src/main/java/io/github/andichrist/objectRelationalMapping/identityField)
- 🛟 [Embedded Value](patterns/src/main/java/io/github/andichrist/objectRelationalMapping/embeddedValue)
- 🛟 [Serialized LOB](patterns/src/main/java/io/github/andichrist/objectRelationalMapping/serializedLOB)
- 🛟 [Inheritance Mapper](patterns/src/main/java/io/github/andichrist/objectRelationalMapping/inheritanceMapper)
- 🛟 [Dependent Mapping](patterns/src/main/java/io/github/andichrist/objectRelationalMapping/dependentMapping)
- 🛟 [Query Object](patterns/src/main/java/io/github/andichrist/objectRelationalMapping/queryObject)

## Nachrichtenübermittlungsmuster (Messaging Patterns)
### Enterprise Integration Patterns

- 🦠 [Messaging Mapper](patterns/src/main/java/io/github/andichrist/messagingPatterns/messagingMapper)
- 🦠 [Message](patterns/src/main/java/io/github/andichrist/messagingPatterns/message)
- 🦠 [Message Broker](patterns/src/main/java/io/github/andichrist/messagingPatterns/messageBroker)

## Microservice- und Resilienzmuster (Microservice & Resilience Patterns)

- 🧯 [Schutzschalter (Circuit Breaker)](patterns/src/main/java/io/github/andichrist/microservices/circuitBreaker)
- 🧯 [Schott (Bulkhead)](patterns/src/main/java/io/github/andichrist/microservices/bulkhead)
- [Wiederholung mit Backoff (Retry)](patterns/src/main/java/io/github/andichrist/microservices/retry)
- 🧩 [Event Sourcing](patterns/src/main/java/io/github/andichrist/microservices/eventSourcing)
- 🧩 [Command-Query Responsibility Segregation (CQRS)](patterns/src/main/java/io/github/andichrist/microservices/cqrs) — aufbauend auf Event Sourcing
- 🧩 [Saga (Orchestrierung)](patterns/src/main/java/io/github/andichrist/microservices/saga)
- [Event-Driven Architecture (Choreografie)](patterns/src/main/java/io/github/andichrist/microservices/eventDriven) — derselbe Bestellablauf wie die Saga, ohne Orchestrator
- 🧩 [Würgefeige (Strangler Fig)](patterns/src/main/java/io/github/andichrist/microservices/stranglerFig)
- 🧩 [Service Discovery (client-seitig)](patterns/src/main/java/io/github/andichrist/microservices/serviceDiscovery)
- 🧩 [API Gateway](patterns/src/main/java/io/github/andichrist/microservices/apiGateway)

## Sonstige

- [Data Access Object](patterns/src/main/java/io/github/andichrist/other/dataAccessObject)
- [Dependency Injection](patterns/src/main/java/io/github/andichrist/other/dependencyInjection)
- [Fluent Interface](patterns/src/main/java/io/github/andichrist/other/fluentInterface)
- [Inversion of Control (IoC)](patterns/src/main/java/io/github/andichrist/other/inversionOfControl)
- [Publish–subscribe](patterns/src/main/java/io/github/andichrist/other/observerObservable)
- [Remote Command](patterns/src/main/java/io/github/andichrist/other/remoteCommand)
- [Repository](patterns/src/main/java/io/github/andichrist/other/repository)
- [Service-Locator](patterns/src/main/java/io/github/andichrist/other/serviceLocator)
- [Specification](patterns/src/main/java/io/github/andichrist/other/specification)
- [Business Delegate](patterns/src/main/java/io/github/andichrist/other/businessDelegate)
- [Connection Pool](patterns/src/main/java/io/github/andichrist/other/connectionPool)

## Tests und Qualitätsprüfung (QA)

### Muster (mit Code-Beispiel)

- [Page Object Pattern](patterns/src/main/java/io/github/andichrist/testing/pageObject)
- [Test Doubles (Dummy, Stub, Fake, Spy, Mock)](patterns/src/test/java/io/github/andichrist/testing/testDoubles)
- [Test Data Builder](patterns/src/test/java/io/github/andichrist/testing/testDataBuilder)
- [Data-Driven Testing](patterns/src/test/java/io/github/andichrist/testing/dataDriven)
- [Teststruktur: AAA & Given-When-Then](patterns/src/test/java/io/github/andichrist/testing/structure)

### Praktiken und Vorgehen

- Test-Driven Development (TDD)
  
    _Bei dieser Praxis schreiben Entwickler zuerst Tests, bevor sie den eigentlichen Code schreiben. Dies fördert die Planung, führt zu besserer Testabdeckung und hilft bei der Gestaltung von Code, der einfacher zu testen ist._

- Behavior-Driven Development (BDD)

    _Eine Erweiterung von TDD, bei der Tests in einer natürlicheren Sprache geschrieben werden, um das Verhalten der Anwendung zu beschreiben. Dies erleichtert die Kommunikation zwischen Entwicklern, Testern und Nicht-Technikern._

- Continuous Integration (CI) und Continuous Deployment (CD)

    _Automatisierung von Build-, Test- und Bereitstellungsprozessen, um eine schnellere und zuverlässigere Bereitstellung von Software sicherzustellen._

- Regression Testing

    _Das regelmäßige Ausführen von Tests, um sicherzustellen, dass neue Codeänderungen keine bestehende Funktionalität beeinträchtigen._

- Load Testing und Performance Testing

    _Prüfen der Leistung und Skalierbarkeit einer Anwendung unter verschiedenen Belastungsbedingungen._

- Exploratory Testing

    _Manuelles Testen, bei dem Tester die Anwendung erkunden und unerwartete Fehler oder Schwachstellen entdecken._

- Test Prioritization

    _Festlegen der Reihenfolge, in der Tests ausgeführt werden sollen, um kritische Bereiche zuerst abzudecken._

- Code Reviews

    _Gemeinsame Überprüfung des Codes durch mehrere Entwickler, um Fehler zu finden und Best Practices zu fördern._

- Pair Testing

    _Gemeinsames Testen durch zwei Tester oder ein Tester-Entwickler-Paar, um unterschiedliche Perspektiven und Ideen einzubringen._

---

### Quellen

⭐️ : Erich Gamma, Richard Helm, Ralph E. Johnson, John Vlissides: Entwurfsmuster. Elemente wiederverwendbarer objektorientierter Software

🛟 : Martin Fowler: Patterns of Enterprise Application Architecture

⚙️ : Stuart Sierra - Functional Design Patterns

🦠 : Gregor Hohpe, Bobby Woolf: Enterprise Integration Patterns: Designing, Building, and Deploying Messaging Solutions

🧯 : Michael T. Nygard: Release It! Design and Deploy Production-Ready Software

🧩 : Chris Richardson: Microservices Patterns (https://microservices.io)

---

### Links

- https://camel.apache.org/
- https://de.wikipedia.org/wiki/Entwurfsmuster
- https://www.infoq.com/presentations/Clojure-Design-Patterns/

