package app.gtaportinfo;

import java.util.Locale;

final class I18n {
    static boolean english;
    static void use(boolean en) {
        english=en;
        Locale.setDefault(Locale.Category.DISPLAY,en?Locale.ENGLISH:Locale.forLanguageTag("ru"));
        javax.swing.JComponent.setDefaultLocale(Locale.getDefault(Locale.Category.DISPLAY));
    }
    static String tr(String ru,String en){return english?en:ru;}
    static String unit(){return tr(" ГБ"," GB");}
}
