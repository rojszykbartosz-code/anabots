package pl.anaboty.gui;

/**
 * Niebieski motyw Anaboty + runtime customizacja kolorów.
 * Wartości ARGB (signed int jak w Minecraft draw).
 */
public final class Theme {
   // Domyślny niebieski styl
   private static int panel = 0xE00A1628;          // półprzezroczysty ciemny navy
   private static int panelSolid = 0xFF0B1A2E;
   private static int headTop = 0xFF0E2A4A;
   private static int headBottom = 0xFF0A1F38;
   private static int sub = 0xFF0C2038;
   private static int field = 0xFF071422;
   private static int rowHover = 0xFF123050;
   private static int rowSelected = 0xFF153A5C;
   private static int outline = 0xFF1E4A72;
   private static int outlineHover = 0xFF2E6AA0;
   private static int accent = 0xFF2F7FEA;         // jasny niebieski
   private static int accentDark = 0xFF1A5BB8;
   private static int gold = 0xFFF2C14E;
   private static int red = 0xFFEF5350;
   private static int redDark = 0xFFC62828;
   private static int orange = 0xFFFFA726;
   private static int text = 0xFFE8F1FF;
   private static int textDim = 0xFF8BA3C7;
   private static int textFaint = 0xFF5A7394;
   private static int off = 0xFF1A2A3C;
   private static int ink = 0xFF050D18;
   private static int success = 0xFF26A69A;
   private static int panelSoft = 0xFF0F243C;

   private Theme() {}

   public static int PANEL() { return panel; }
   public static int PANEL_SOLID() { return panelSolid; }
   public static int HEAD_TOP() { return headTop; }
   public static int HEAD_BOTTOM() { return headBottom; }
   public static int SUB() { return sub; }
   public static int FIELD() { return field; }
   public static int ROW_HOVER() { return rowHover; }
   public static int ROW_SELECTED() { return rowSelected; }
   public static int OUTLINE() { return outline; }
   public static int OUTLINE_HOVER() { return outlineHover; }
   public static int ACCENT() { return accent; }
   public static int ACCENT_DARK() { return accentDark; }
   public static int GOLD() { return gold; }
   public static int RED() { return red; }
   public static int RED_DARK() { return redDark; }
   public static int ORANGE() { return orange; }
   public static int TEXT() { return text; }
   public static int TEXT_DIM() { return textDim; }
   public static int TEXT_FAINT() { return textFaint; }
   public static int OFF() { return off; }
   public static int INK() { return ink; }
   public static int SUCCESS() { return success; }
   public static int PANEL_SOFT() { return panelSoft; }

   // Kompatybilność ze starymi polami public static final (używanymi w kodzie)
   public static final int PANEL = 0xE00A1628;
   public static final int PANEL_SOLID = 0xFF0B1A2E;
   public static final int HEAD_TOP = 0xFF0E2A4A;
   public static final int HEAD_BOTTOM = 0xFF0A1F38;
   public static final int SUB = 0xFF0C2038;
   public static final int FIELD = 0xFF071422;
   public static final int ROW_HOVER = 0xFF123050;
   public static final int ROW_SELECTED = 0xFF153A5C;
   public static final int OUTLINE = 0xFF1E4A72;
   public static final int OUTLINE_HOVER = 0xFF2E6AA0;
   public static final int ACCENT = 0xFF2F7FEA;
   public static final int ACCENT_DARK = 0xFF1A5BB8;
   public static final int GOLD = 0xFFF2C14E;
   public static final int RED = 0xFFEF5350;
   public static final int RED_DARK = 0xFFC62828;
   public static final int ORANGE = 0xFFFFA726;
   public static final int TEXT = 0xFFE8F1FF;
   public static final int TEXT_DIM = 0xFF8BA3C7;
   public static final int TEXT_FAINT = 0xFF5A7394;
   public static final int OFF = 0xFF1A2A3C;
   public static final int INK = 0xFF050D18;
   public static final int SUCCESS = 0xFF26A69A;
   public static final int PANEL_SOFT = 0xFF0F243C;

   public static int accent() { return accent; }
   public static int panelSolid() { return panelSolid; }

   public static void setAccent(int argb) {
      accent = argb | 0xFF000000;
      accentDark = darken(accent, 0.25f);
      outline = blend(accent, 0xFF0B1A2E, 0.45f);
      outlineHover = blend(accent, 0xFFFFFFFF, 0.15f);
      rowSelected = blend(accent, 0xFF0B1A2E, 0.55f);
      rowHover = blend(accent, 0xFF0B1A2E, 0.65f);
   }

   public static void setPanel(int argb) {
      panelSolid = argb | 0xFF000000;
      panel = (panelSolid & 0x00FFFFFF) | 0xE0000000;
      headTop = lighten(panelSolid, 0.08f);
      headBottom = panelSolid;
      sub = lighten(panelSolid, 0.04f);
      field = darken(panelSolid, 0.15f);
      panelSoft = lighten(panelSolid, 0.06f);
      off = lighten(panelSolid, 0.1f);
      ink = darken(panelSolid, 0.35f);
   }

   public static void resetBlue() {
      setPanel(0xFF0B1A2E);
      setAccent(0xFF2F7FEA);
      text = 0xFFE8F1FF;
      textDim = 0xFF8BA3C7;
      textFaint = 0xFF5A7394;
      gold = 0xFFF2C14E;
      red = 0xFFEF5350;
      success = 0xFF26A69A;
   }

   private static int darken(int c, float amount) {
      int a = (c >>> 24) & 0xFF;
      int r = (int) (((c >> 16) & 0xFF) * (1f - amount));
      int g = (int) (((c >> 8) & 0xFF) * (1f - amount));
      int b = (int) ((c & 0xFF) * (1f - amount));
      return a << 24 | r << 16 | g << 8 | b;
   }

   private static int lighten(int c, float amount) {
      int a = (c >>> 24) & 0xFF;
      int r = (c >> 16) & 0xFF;
      int g = (c >> 8) & 0xFF;
      int b = c & 0xFF;
      r = Math.min(255, (int) (r + (255 - r) * amount));
      g = Math.min(255, (int) (g + (255 - g) * amount));
      b = Math.min(255, (int) (b + (255 - b) * amount));
      return a << 24 | r << 16 | g << 8 | b;
   }

   private static int blend(int a, int b, float t) {
      int aa = (a >>> 24) & 0xFF, ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
      int ba = (b >>> 24) & 0xFF, br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
      return ((int)(aa + (ba - aa) * t) << 24)
           | ((int)(ar + (br - ar) * t) << 16)
           | ((int)(ag + (bg - ag) * t) << 8)
           |  (int)(ab + (bb - ab) * t);
   }
}
