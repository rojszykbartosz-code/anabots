package pl.anaboty.bot;

import java.lang.reflect.Field;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.class_124;
import net.minecraft.class_2561;
import pl.anaboty.AnabotyClient;

/**
 * Automatyczna rejestracja / logowanie botów.
 *
 * Format rejestracji (zgodny z serwerami z kodem na czacie):
 *   /register (haslo) (haslo) (6 cyfr z czatu)
 *
 * Kod to sześć cyfr, które serwer pisze na czacie (też gdy przychodzi w osobnej
 * wiadomości niż prompt "/register"). Jeśli serwer nie podaje kodu, wysyłane jest
 * zwykłe "/register haslo haslo".
 *
 * Wywoływane z początku Bot.watch(); wyłącza stary mechanizm (authTries),
 * żeby komenda nie poszła dwa razy.
 */
final class AuthHook {
   /** Dokładnie sześć cyfr, nie będących częścią dłuższej liczby. */
   private static final Pattern SIX = Pattern.compile("(?<![0-9])([0-9]{6})(?![0-9])");
   /** Sześć cyfr rozdzielonych pojedynczą spacją lub myślnikiem: "1 2 3 4 5 6", "123-456". */
   private static final Pattern SIX_SPACED = Pattern.compile("(?<![0-9])[0-9](?:[ \\-][0-9]){5}(?![0-9])|(?<![0-9])[0-9]{3}[ \\-][0-9]{3}(?![0-9])");
   private static final Pattern LABELED = Pattern.compile(
      "(?i)(?:kod|code|captcha|capcha|chaptcha|numer|number)[^0-9A-Za-z]{0,16}([0-9A-Za-z]{3,8})"
   );
   private static final Pattern MATH = Pattern.compile(
      "(?i)(?:ile\\s*(?:to|wynosi|jest)?|rozwiąż|solve|math|oblicz)?\\s*([0-9]{1,3})\\s*([+\\-*/x×])\\s*([0-9]{1,3})"
   );

   private static final long CODE_TTL_MS = 25_000L;
   private static final long RESEND_GAP_MS = 6_000L;
   private static final int MAX_TRIES = 8;

   private static final ScheduledExecutorService SCHEDULER = Executors.newSingleThreadScheduledExecutor(r -> {
      Thread t = new Thread(r, "anaboty-auth");
      t.setDaemon(true);
      return t;
   });

   private static final Map<Object, State> STATES = new WeakHashMap<>();

   private static final class State {
      long registerSeenAt;
      String lastCode;
      long lastCodeAt;
      String lastKey = "";
      long lastSendAt;
      int tries;
      boolean registerPending;
   }

   private AuthHook() {
   }

   static void onMessage(Bot bot, class_2561 text) {
      try {
         handle(bot, text);
      } catch (Throwable ignored) {
         // auth nie może wywrócić pętli sieciowej bota
      }
   }

   private static void handle(Bot bot, class_2561 text) throws Exception {
      // Stary mechanizm w Bot.watch() ma się nie odpalać - obsługujemy to tutaj.
      setInt(bot, "authTries", 1000);
      if (!AnabotyClient.autoAuth) {
         return;
      }
      if (getBool(bot, "rulesClicked")) {
         return;
      }

      String plain = strip(text.getString());
      if (plain == null || plain.isBlank()) {
         return;
      }
      String lower = plain.toLowerCase(Locale.ROOT);
      long now = System.currentTimeMillis();

      boolean register = lower.contains("/register") || lower.contains("/reg ")
         || lower.contains("zarejestruj") || lower.contains("zarejestrować");
      boolean login = lower.contains("/login") || lower.contains("zaloguj");
      boolean hint = lower.contains("captcha") || lower.contains("capcha") || lower.contains("kod")
         || lower.contains("code") || lower.contains("wpisz") || lower.contains("podaj");

      State st;
      synchronized (STATES) {
         st = STATES.computeIfAbsent(bot, k -> new State());
      }

      String six = findSixDigits(plain);
      synchronized (st) {
         if (six != null) {
            st.lastCode = six;
            st.lastCodeAt = now;
         }
         if (register) {
            st.registerSeenAt = now;
         }
      }
      boolean recentRegister;
      synchronized (st) {
         recentRegister = now - st.registerSeenAt <= CODE_TTL_MS;
      }

      if (register || (login && !recentRegister) || ((hint || six != null) && recentRegister && !login)) {
         holdMovement(bot);
      }

      if (login && !register) {
         String code = six != null ? six : fallbackCode(plain);
         send(bot, st, false, code, now, 1200L + ThreadLocalRandom.current().nextInt(1200));
         return;
      }

      if (register) {
         if (six != null) {
            // prompt i kod w jednej wiadomości
            send(bot, st, true, six, now, 700L + ThreadLocalRandom.current().nextInt(700));
         } else {
            // prompt bez kodu: chwila czekania, kod może przyjść osobną wiadomością
            scheduleRegister(bot, st, plain);
         }
         return;
      }

      if (recentRegister && !login) {
         // sam kod na czacie po prompcie /register
         String code = six != null ? six : (hint ? fallbackCode(plain) : null);
         if (code != null) {
            send(bot, st, true, code, now, 600L + ThreadLocalRandom.current().nextInt(600));
         }
      }
   }

   /** Rejestracja bez kodu w tej samej wiadomości: czeka na kod z czatu, a jak go nie ma - wysyła zwykły /register. */
   private static void scheduleRegister(Bot bot, State st, String plain) {
      synchronized (st) {
         if (st.registerPending) {
            return;
         }
         st.registerPending = true;
      }
      long delay = 1800L + ThreadLocalRandom.current().nextInt(900);
      SCHEDULER.schedule(() -> {
         try {
            long now = System.currentTimeMillis();
            String code;
            synchronized (st) {
               st.registerPending = false;
               code = st.lastCode != null && now - st.lastCodeAt <= CODE_TTL_MS ? st.lastCode : null;
            }
            if (code == null) {
               code = fallbackCode(plain);
            }
            send(bot, st, true, code, now, 0L);
         } catch (Throwable ignored) {
         }
      }, delay, TimeUnit.MILLISECONDS);
   }

   private static void send(Bot bot, State st, boolean register, String code, long now, long delayMs) {
      final String pw = AnabotyClient.password == null ? "" : AnabotyClient.password;
      final String cmd;
      if (register) {
         cmd = "/register " + pw + " " + pw + (code != null && !code.isEmpty() ? " " + code : "");
      } else {
         cmd = "/login " + pw + (code != null && !code.isEmpty() ? " " + code : "");
      }
      String key = (register ? "R:" : "L:") + (code == null ? "" : code);
      synchronized (st) {
         if (st.tries >= MAX_TRIES) {
            return;
         }
         if (key.equals(st.lastKey) && now - st.lastSendAt < RESEND_GAP_MS) {
            return;
         }
         st.lastKey = key;
         st.lastSendAt = now;
         st.tries++;
      }
      final String shown = pw.isEmpty() ? cmd : cmd.replace(pw, "***");
      final String codeShown = code;
      Runnable job = () -> {
         try {
            log(bot, "[Bot] Auth: " + shown + (codeShown != null ? " (kod=" + codeShown + ")" : ""));
            bot.chat(cmd);
         } catch (Throwable ignored) {
         }
      };
      if (delayMs <= 0L) {
         job.run();
      } else {
         SCHEDULER.schedule(job, delayMs, TimeUnit.MILLISECONDS);
      }
   }

   /** Sześć cyfr z czatu (priorytet): "123456", "123 456", "1-2-3-4-5-6". */
   static String findSixDigits(String plain) {
      if (plain == null) {
         return null;
      }
      Matcher m = SIX.matcher(plain);
      if (m.find()) {
         return m.group(1);
      }
      Matcher sp = SIX_SPACED.matcher(plain);
      if (sp.find()) {
         String digits = sp.group().replaceAll("[^0-9]", "");
         if (digits.length() == 6) {
            return digits;
         }
      }
      return null;
   }

   /** Kody inne niż 6 cyfr (stare captche): oznaczony kod z cyfrą albo proste działanie. */
   private static String fallbackCode(String plain) {
      if (plain == null) {
         return null;
      }
      Matcher lab = LABELED.matcher(plain);
      while (lab.find()) {
         String g = lab.group(1);
         if (g.chars().anyMatch(Character::isDigit)) {
            return g;
         }
      }
      Matcher m = MATH.matcher(plain);
      if (m.find()) {
         try {
            int a = Integer.parseInt(m.group(1));
            int b = Integer.parseInt(m.group(3));
            switch (m.group(2)) {
               case "+":
                  return String.valueOf(a + b);
               case "-":
                  return String.valueOf(a - b);
               case "*":
               case "x":
               case "×":
                  return String.valueOf(a * b);
               case "/":
                  return b == 0 ? null : String.valueOf(a / b);
               default:
                  return null;
            }
         } catch (Exception ignored) {
         }
      }
      return null;
   }

   private static String strip(String s) {
      return s == null ? null : s.replaceAll("§.", "");
   }

   // ---- dostęp do prywatnych pól Bot (odbicie, żeby nie ruszać reszty klasy) ----

   private static Field field(Bot bot, String name) throws Exception {
      Field f = Bot.class.getDeclaredField(name);
      f.setAccessible(true);
      return f;
   }

   private static void setInt(Bot bot, String name, int value) throws Exception {
      field(bot, name).setInt(bot, value);
   }

   private static boolean getBool(Bot bot, String name) throws Exception {
      return field(bot, name).getBoolean(bot);
   }

   private static void holdMovement(Bot bot) {
      try {
         Number tick = (Number) field(bot, "tickCount").get(bot);
         Field hold = field(bot, "authHold");
         long want = tick.longValue() + 400L;
         if (hold.getLong(bot) < want) {
            hold.setLong(bot, want);
         }
      } catch (Throwable ignored) {
      }
   }

   private static void log(Bot bot, String message) {
      try {
         bot.log(class_2561.method_43470(message).method_27692(class_124.field_1065));
      } catch (Throwable ignored) {
      }
   }
}
