# okay-calc

Exact arithmetic with units, no dependencies; JVM, Scala.js and Scala Native.

- `Rational`: exact fractions (`0.1 + 0.2 = 3/10`).
- `Dim`, `SiUnit`, `Units`, `Quantity`: SI dimensions, "100 km/h", conversions.
- `Expr`: parse (`$id`, `1.5e3`, `sin(30°)`, `5[V] / 100[ohm]`, `x^0.5`), exact evaluation (a flag says when a step had
  to be a decimal), dimension check, `isolate` (an equation solved for one unknown), and the functions
  `sqrt ln exp sin cos tan abs min max floor ceil round`, `fact comb perm gcd lcm mod`, `pv fv pmt npv irr`.

```scala
import okay.calc.*
Expr.parse("5[V] / 100[ohm]").flatMap(Expr.eval(_, Map.empty))   // 1/20 (A)
```

Used by okay-weft's `calc` subsystem and okay-teach's equations engine (laws as data, a solver).

```scala
resolvers += "okay-calc" at "https://okay-effects.github.io/okay-calc/maven"
libraryDependencies += "io.github.okay-effects" %%% "okay-calc" % "0.1.0"
```
