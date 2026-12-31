package okay.calc

/** AN EXACT NUMBER: a fraction of two integers in lowest terms, the denominator positive (specs/equations.md §1) */
final case class Rational private (n: BigInt, d: BigInt):
  def +(o: Rational): Rational = Rational(n * o.d + o.n * d, d * o.d)
  def -(o: Rational): Rational = Rational(n * o.d - o.n * d, d * o.d)
  def *(o: Rational): Rational = Rational(n * o.n, d * o.d)
  def /(o: Rational): Rational = Rational(n * o.d, d * o.n)
  def unary_- : Rational = Rational(-n, d)
  def pow(k: Int): Rational = if k >= 0 then Rational(n.pow(k), d.pow(k)) else Rational(d.pow(-k), n.pow(-k))
  def isZero: Boolean = n == 0
  def signum: Int = n.signum
  def toBigDecimal: BigDecimal = BigDecimal(n) / BigDecimal(d)
  override def toString: String = if d == 1 then n.toString else s"$n/$d"
  /** as a person reads it: an integer, else a decimal to `digits` significant figures */
  def show(digits: Int = 6): String =
    if d == 1 then n.toString
    else toBigDecimal.round(new java.math.MathContext(digits)).bigDecimal.stripTrailingZeros.toPlainString

object Rational:
  def apply(n: BigInt, d: BigInt = 1): Rational =
    require(d != 0, "a zero denominator")
    val g = n.gcd(d).max(1)
    val s = if d < 0 then -1 else 1
    new Rational(s * n / g, s * d / g)
  def apply(i: Int): Rational = apply(BigInt(i))
  val zero: Rational = apply(0)
  val one: Rational = apply(1)
  /** a decimal as written ("12.5", "1e3", "0,25"), exactly */
  def parse(s: String): Option[Rational] =
    scala.util.Try(BigDecimal(s.trim.replace(',', '.'))).toOption.map(of)
  def of(b: BigDecimal): Rational =
    val u = b.bigDecimal.stripTrailingZeros
    if u.scale <= 0 then apply(BigInt(u.toBigIntegerExact)) else apply(BigInt(u.unscaledValue), BigInt(10).pow(u.scale))

/** A DIMENSION: integer exponents over the SI base — length, mass, time, current, temperature, amount, luminosity */
final case class Dim(e: Vector[Int]):
  def *(o: Dim): Dim = Dim(e.zip(o.e).map(_ + _))
  def /(o: Dim): Dim = Dim(e.zip(o.e).map(_ - _))
  def pow(k: Int): Dim = Dim(e.map(_ * k))
  /** the square root, when every exponent is even */
  def sqrt: Option[Dim] = Option.when(e.forall(_ % 2 == 0))(Dim(e.map(_ / 2)))
  def isNone: Boolean = e.forall(_ == 0)
  override def toString: String =
    val names = Vector("m", "kg", "s", "A", "K", "mol", "cd")
    val parts = names.zip(e).filter(_._2 != 0).map((u, k) => if k == 1 then u else s"$u^$k")
    if parts.isEmpty then "1" else parts.mkString("·")

object Dim:
  val none: Dim = Dim(Vector.fill(7)(0))
  private def base(i: Int) = Dim(Vector.tabulate(7)(j => if i == j then 1 else 0))
  val length: Dim = base(0); val mass: Dim = base(1); val time: Dim = base(2); val current: Dim = base(3)
  val temperature: Dim = base(4); val amount: Dim = base(5); val luminosity: Dim = base(6)

/** A UNIT: its dimension and its scale to the coherent SI unit (exact) */
final case class SiUnit(name: String, dim: Dim, scale: Rational)

/**
 * THE UNITS' CATALOG (specs/equations.md §1): the SI base and derived units, the prefixes, common non-SI units; and
 * unit expressions written with `*`, `/`, `^` ("m/s^2", "kg*m/s^2", "km/h").
 */
object Units:
  import Dim.*
  private def r(n: Int, d: Int = 1) = Rational(BigInt(n), BigInt(d))
  private val newton = mass * length / time.pow(2)
  private val joule = newton * length
  private val named: Vector[SiUnit] = Vector(
    SiUnit("m", length, r(1)), SiUnit("g", mass, r(1, 1000)), SiUnit("s", time, r(1)), SiUnit("A", current, r(1)),
    SiUnit("K", temperature, r(1)), SiUnit("mol", amount, r(1)), SiUnit("cd", luminosity, r(1)),
    SiUnit("N", newton, r(1)), SiUnit("J", joule, r(1)), SiUnit("W", joule / time, r(1)),
    SiUnit("Pa", newton / length.pow(2), r(1)), SiUnit("Hz", none / time, r(1)),
    SiUnit("Bq", none / time, r(1)), SiUnit("bar", newton / length.pow(2), r(100000)),
    SiUnit("atm", newton / length.pow(2), r(101325)), SiUnit("L", length.pow(3), r(1, 1000)), SiUnit("C", current * time, r(1)),
    SiUnit("V", joule / (current * time), r(1)), SiUnit("Ω", joule / (current * time) / current, r(1)), SiUnit("ohm", joule / (current * time) / current, r(1)),
    SiUnit("min", time, r(60)), SiUnit("h", time, r(3600)), SiUnit("l", length.pow(3), r(1, 1000)),
    SiUnit("t", mass, r(1000)), SiUnit("Wh", joule, r(3600)), SiUnit("d", time, r(86400)),
    // the electronvolt: exact, as the charge of the electron is by the SI of 2019
    SiUnit("eV", joule, Rational(BigInt(1602176634), BigInt(10).pow(28))),
    SiUnit("week", time, r(604800)), SiUnit("yr", time, r(31557600)))   // the Julian year, 365.25 d
  /** the units a task writes as words: "3 years", "2 hours", "a day" */
  private val words: Map[String, String] = Map("sec" -> "s", "second" -> "s", "minute" -> "min", "mins" -> "min",
    "hour" -> "h", "hr" -> "h", "hrs" -> "h", "day" -> "d", "year" -> "yr", "yrs" -> "yr", "y" -> "yr",
    "liter" -> "l", "litre" -> "l", "gram" -> "g", "meter" -> "m", "metre" -> "m",
    "becquerel" -> "Bq", "atmosphere" -> "atm", "electronvolt" -> "eV", "electron-volt" -> "eV")
  /** a word to its symbol, the plural too ("years"); a symbol is never read as a plural ("ms" stays milliseconds) */
  private def word(name: String): String =
    val singular = if name.length > 3 && name.endsWith("s") then name.dropRight(1) else name
    words.get(name).orElse(words.get(singular)).orElse(Option.when(singular == "week")("week")).getOrElse(name)
  private val prefixes: Vector[(String, Rational)] = Vector("G" -> r(1000000000), "M" -> r(1000000), "k" -> r(1000),
    "c" -> r(1, 100), "m" -> r(1, 1000), "µ" -> r(1, 1000000), "u" -> r(1, 1000000), "n" -> r(1, 1000000000),
    "p" -> Rational(1, BigInt(10).pow(12)), "f" -> Rational(1, BigInt(10).pow(15)))
  private val prefixed = Set("m", "g", "s", "N", "J", "W", "Pa", "Hz", "C", "V", "Ω", "ohm", "A", "Wh", "l", "L", "mol",
    "eV", "Bq", "bar")

  /** one unit by name, with a prefix where the unit takes one (`kg` is a prefixed `g`) */
  def one(name: String): Option[SiUnit] =
    val n = word(name)
    named.find(_.name == n).map(u => if n == name then u else u.copy(name = name)).orElse(prefixes.collectFirst {
      case (p, k) if name.startsWith(p) && prefixed(name.drop(p.length)) =>
        named.find(_.name == name.drop(p.length)).map(u => SiUnit(name, u.dim, u.scale * k)) }.flatten)

  /** a unit expression: factors joined by `*` or `·`, the one after a `/` divided by; a factor is a unit, `1` ("1/s")
   * or an expression in brackets ("J/(mol*K)"), with an optional power: `^2`, `^(-1)`, `²`, `⁻¹`. "1" alone: none */
  def parse(text: String): Option[SiUnit] =
    val t = raised(text.filterNot(_.isWhitespace))
    if t.isEmpty then Some(SiUnit("1", Dim.none, Rational.one))
    else
      type Got = (Dim, Rational, String)   // and what is left to read
      def times(u: Got, v: Got, sign: Int): Got = (u._1 * v._1.pow(sign), u._2 * v._2.pow(sign), v._3)
      def product(s: String): Option[Got] =
        def more(got: Got): Option[Got] = got._3.headOption match
          case Some('*' | '·') => factor(got._3.drop(1)).flatMap(v => more(times(got, v, 1)))
          case Some('/') => factor(got._3.drop(1)).flatMap(v => more(times(got, v, -1)))
          case _ => Some(got)
        (if s.startsWith("/") then Some((Dim.none, Rational.one, s)) else factor(s)).flatMap(more)
      def factor(s: String): Option[Got] =
        if s.startsWith("(") then product(s.drop(1)).filter(_._3.startsWith(")"))
          .flatMap((d, k, rest) => power(rest.drop(1)).map((e, rest) => (d.pow(e), k.pow(e), rest)))
        else
          val name = s.takeWhile(c => !"*·/^()".contains(c))
          val rest = s.drop(name.length)
          def unit(n: String, e: Int) = one(n).map(u => (u.dim.pow(e), u.scale.pow(e), rest))
          if name == "1" then Some((Dim.none, Rational.one, rest))
          else if rest.startsWith("^") then power(rest).flatMap((e, rest) =>
            one(name).map(u => (u.dim.pow(e), u.scale.pow(e), rest)))
          // "cm2", "m3": the power written as a digit
          else unit(name, 1).orElse(name.lastOption.filter("23".contains(_)).flatMap(c => unit(name.init, c - '0')))
      def power(s: String): Option[(Int, String)] =
        if !s.startsWith("^") then Some((1, s))
        else
          val inside = s.startsWith("^(")
          val n = s.drop(if inside then 2 else 1).takeWhile(c => c.isDigit || c == '-')
          val rest = s.drop(n.length + (if inside then 2 else 1))
          n.toIntOption.filter(_ => !inside || rest.startsWith(")")).map(_ -> (if inside then rest.drop(1) else rest))
      product(t).filter(_._3.isEmpty).map((d, k, _) => SiUnit(text.trim, d, k))
  private val high = "⁰¹²³⁴⁵⁶⁷⁸⁹⁻"
  /** a power written above the line, put after `^` */
  private def raised(s: String): String =
    s.indices.map { i =>
      val at = high.indexOf(s(i).toInt)
      if at < 0 then s(i).toString
      else (if i > 0 && high.indexOf(s(i - 1).toInt) >= 0 then "" else "^") + (if at == 10 then "-" else at.toString)
    }.mkString

/** A QUANTITY: an exact value in coherent SI units, and its dimension */
final case class Quantity(value: Rational, dim: Dim):
  def in(u: SiUnit): Option[Rational] = Option.when(u.dim == dim)(value / u.scale)

object Quantity:
  /** "100 km/h", "9.81 m/s^2", "3,5 kg" */
  def parse(text: String): Option[Quantity] =
    val t = text.trim
    // an `e` is of the number only if its power follows: "3e5 m", but "3eV"
    val i = t.indices.indexWhere { i => val c = t(i)
      !(c.isDigit || c == '.' || c == ',' || c == '-' ||
        (c == 'e' || c == 'E') && t.lift(i + 1).exists(n => n.isDigit || n == '-')) }
    val (num, unit) = if i < 0 then (t, "") else (t.take(i), t.drop(i))
    for v <- Rational.parse(num); u <- Units.parse(unit) yield Quantity(v * u.scale, u.dim)
