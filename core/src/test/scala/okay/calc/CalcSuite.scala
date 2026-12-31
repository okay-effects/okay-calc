package okay.calc

class CalcSuite extends munit.FunSuite:
  private def q(s: String) = Quantity.parse(s).getOrElse(fail(s"not a quantity: $s"))

  test("rationals are exact; units convert exactly: km/h → m/s is 5/18"):
    assertEquals(Rational.parse("0.1").get + Rational.parse("0.2").get, Rational.parse("0.3").get)
    assertEquals(Units.parse("km/h").get.scale, Rational(5) / Rational(18))
    assertEquals(Units.parse("kg*m/s^2").get.dim, Units.parse("N").get.dim)
    assertEquals(q("100 km/h").in(Units.parse("m/s").get), Some(Rational(250) / Rational(9)))
    assertEquals(q("3 kWh").value, Rational(10800000))

  test("units as words and powers as digits: years, days, hours, cm2, m³; a symbol is not a plural"):
    assertEquals(q("2 years").value, Rational(63115200))
    assertEquals(q("3 days").value, Rational(259200))
    assertEquals(q("1 week").value, q("7 d").value)
    assertEquals(q("2 hours").value, q("120 minutes").value)
    assertEquals(q("4 cm2").value, Rational(4) / Rational(10000))
    assertEquals(q("4 cm2").dim, Dim.length.pow(2))
    assertEquals(q("2 m³").dim, Dim.length.pow(3))
    assertEquals(q("5 ms").value, Rational(1) / Rational(200))
    assertEquals(q("3 N/cm2").dim, Units.parse("Pa").get.dim)


class CalcSyntaxSuite extends munit.FunSuite:
  private def ev(s: String, v: Map[String, Rational] = Map.empty) =
    Expr.parse(s).flatMap(Expr.eval(_, v)).map((r, i) => (r.show(8), i))

  test("ids, scientific numbers, functions, constants, degrees") {
    assertEquals(ev("$a * 2 + 1", Map("a" -> Rational(20))), Right(("41", false)))
    assertEquals(ev("1.5e3 / 3"), Right(("500", false)))
    assertEquals(ev("min(3, 2) + max(1, 4) - abs(-2)"), Right(("4", false)))
    assertEquals(ev("sin(30°)").map(_._1), Right("0.5"))
    assertEquals(ev("2 ^ 0.5").map(_._2), Right(true))
    assertEquals(ev("2 ^ -2"), Right(("0.25", false)))
    assertEquals(ev("4 ^ 0.5").map(_._1), Right("2"))
    assert(ev("pi * 2").exists(_._1.startsWith("6.28318")))
    assert(ev("1 / (2 - 2)").isLeft)
    assert(Expr.parse("2 +").isLeft)
  }

  test("quantities in an expression: dimensions are checked") {
    val e = Expr.parse("5[V] / 100[ohm]").toOption.get
    assertEquals(Expr.eval(e, Map.empty).map(_._1.show()), Right("0.05"))
    assertEquals(Expr.dim(e, Map.empty).map(_.toString), Right("A"))
    assert(Expr.dim(Expr.parse("5[V] + 2[A]").toOption.get, Map.empty).isLeft)
    assertEquals(Expr.eval(Expr.parse("100[km/h]").toOption.get, Map.empty).map(_._1.show(4)), Right("27.78"))
  }

class CalcFunctionsSuite extends munit.FunSuite:
  private def ev(s: String) = Expr.parse(s).flatMap(Expr.eval(_, Map.empty)).map((r, i) => (r.show(10), i))

  test("combinatorics and number theory are exact") {
    assertEquals(ev("fact(20)"), Right(("2432902008176640000", false)))
    assertEquals(ev("comb(52, 5)"), Right(("2598960", false)))
    assertEquals(ev("perm(5, 3)"), Right(("60", false)))
    assertEquals(ev("gcd(48, 18) + lcm(4, 6)"), Right(("18", false)))
    assertEquals(ev("mod(-7, 3)"), Right(("2", false)))
  }

  test("finance: a loan payment, a present value, an npv, an irr") {
    assertEquals(ev("pmt(0.01, 12, 1000)").map(_._1), Right("88.84878868"))
    assertEquals(ev("fv(0.05, 2, 100)"), Right(("205", false)))
    assertEquals(ev("npv(0.1, -100, 110)"), Right(("0", false)))
    assert(ev("irr(-100, 110)").exists(_._1.startsWith("0.1")))
    assert(ev("irr(1, 2)").isLeft)
  }

  test("an expression as printed has the same value when it is read again") {
    val at = Map("a" -> Rational(3), "b" -> Rational(5), "c" -> Rational(7))
    val forms = List("a / (b * c)", "a / (b / c)", "a / b / c", "a * (b / c)", "(a * b)^2", "(a / b)^2", "(a^2)^3", "a^2^3",
      "a / b^2", "a / (b + c)", "(a - b)^3", "a - (b - c)", "-a * b", "(-a)^2", "(0 - 2)^2", "a^-2", "pi * a^2",
      "sqrt(a * b) / (2 * c)", "a^2 / (2 * b) - a^4 / (8 * b^3 * c^2)")
    for f <- forms do
      val e = Expr.parse(f).fold(w => fail(s"$f: $w"), identity)
      val again = Expr.parse(e.toString).fold(w => fail(s"$f printed as $e: $w"), identity)
      assertEquals(Expr.eval(again, at), Expr.eval(e, at), s"$f printed as $e")
    assertEquals(Expr.parse("p^2 / (2 * m)").map(_.toString), Right("p^2 / (2 * m)"))
    assertEquals(Expr.parse("1/2 * m * v^2").map(_.toString), Right("1 / 2 * m * v^2"))
    assertEquals(Expr.Pow(Expr.Num(Rational(-2)), 2).toString, "(-2)^2")
  }

  test("-x has the dimension of x") {
    val dims = Map("m" -> Dim.mass, "t" -> Dim.time)
    assertEquals(Expr.parse("-m * t").flatMap(Expr.dim(_, dims)), Right(Dim.mass * Dim.time))
    assertEquals(Expr.parse("-m + 2 * m").flatMap(Expr.dim(_, dims)), Right(Dim.mass))
    assert(Expr.parse("1 - m").flatMap(Expr.dim(_, dims)).isLeft)
  }

  test("the electronvolt, with its prefixes and its word; an e before a letter is of the unit, not of the number") {
    def j(s: String) = Quantity.parse(s).fold(fail(s))(q => (q.value.toBigDecimal.toDouble, q.dim))
    val joule = Quantity.parse("1 J").get.dim
    for s <- Vector("1 eV", "1eV", "1 electronvolt", "0.001 keV") do assertEquals(j(s), (1.602176634e-19, joule), s)
    assertEquals(j("2 electronvolts"), (3.204353268e-19, joule))
    assertEquals(j("13.6 MeV")._1, 13.6 * 1.602176634e-13, 1e-26)
    assertEquals(Quantity.parse("3e5 m"), Quantity.parse("300 km"))
    assertEquals(Quantity.parse("3e-9 m"), Quantity.parse("3 nm"))
    assertEquals(Quantity.parse("5 pm"), Quantity.parse("5000 fm"))
  }

  test("a unit as books write it: one over a second, brackets, a power above the line") {
    def u(s: String) = Units.parse(s).map(u => (u.dim, u.scale)).getOrElse(fail(s"not a unit: $s"))
    for one <- Vector("1/s", "/s", "s^-1", "s^(-1)", "s⁻¹", "Bq", "becquerel", "becquerels") do
      assertEquals(u(one), u("Hz"), one)
    for gas <- Vector("J/(mol*K)", "J / (mol·K)", "J/mol/K", "J*(mol*K)^-1", "(L·kPa)/(mol·K)", "J·mol⁻¹·K⁻¹") do
      assertEquals(u(gas), u("J*mol^-1*K^-1"), gas)
    assertEquals(u("N·m^(2)/C^(2)"), u("N*m²/C²"))
    assertEquals(u("J/mol*K"), u("J*K/mol"))   // as before: only what is next to the stroke is under it
    assertEquals(u("(m/s)^2"), u("m2/s2"))
    assertEquals(u("mL"), u("cm3"))
    assertEquals(Quantity.parse("1 atm"), Quantity.parse("101325 Pa"))
    assertEquals(Quantity.parse("0.1 1/s"), Quantity.parse("0.1 Hz"))
    for no <- Vector("J/(mol*K", "J)", "()", "^2", "s^", "s^(2", "1/", "x/s", "(s)x") do
      assertEquals(Units.parse(no), None, no)
  }
