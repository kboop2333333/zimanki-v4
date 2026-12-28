package pl.fake;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.Collectors;

/** Zmienia TYLKO napis na twoim ekranie. Prawdziwe obrażenia ustala serwer. */
public class FakeOstrzenie implements ClientModInitializer {
    private final Random random = new Random();
    // miecze ostrzalkowane w tym uruchomieniu gry (po restarcie mapa jest pusta)
    private final Map<String, Integer> miecze = new HashMap<>();
    private Integer fake;                 // ostatni wylosowany
    private int numer = 0;                // ktore losowanie
    private long klikniecie = 0;          // kiedy kliknieto w ostrzalce
    private String kliknietyMiecz = "";   // nazwa kliknietego miecza
    private String podKursorem = "";
    private long najechanoNaMiecz = 0;

    @Override
    public void onInitializeClient() {
        ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
            boolean wOstrzalce = lines.stream().anyMatch(l -> l.getString().contains("wylosowa"));
            String nazwa = lines.isEmpty() ? "" : lines.get(0).getString();
            if (wOstrzalce) {
                najechanoNaMiecz = System.currentTimeMillis();
                podKursorem = nazwa;
            }

            String klucz = klucz(lines);
            boolean maProcent = lines.stream().anyMatch(l -> l.getString().contains("Zadaje"));
            // 8 sekund po kliknieciu: zapamietaj ten miecz (takze gdy okno sie zamknelo)
            if (System.currentTimeMillis() - klikniecie < 8000
                    && (wOstrzalce || maProcent) && nazwa.equals(kliknietyMiecz)) {
                miecze.put(klucz, fake);
            }
            Integer pokaz = miecze.get(klucz);
            if (pokaz == null) return;    // inny miecz: zostaje prawdziwy napis

            for (int i = 0; i < lines.size(); i++) {
                if (!lines.get(i).getString().contains("Zadaje")) continue;
                String wartosc = (pokaz > 0 ? "+" : "") + pokaz + "%";
                lines.set(i, Text.literal("Zadaje: ").formatted(Formatting.WHITE)
                        .append(Text.literal(wartosc).formatted(kolor(pokaz))));
            }
        });

        ScreenEvents.AFTER_INIT.register((client, screen, width, height) ->
            ScreenMouseEvents.beforeMouseClick(screen).register((s, x, y, button) -> {
                // klik w miecz w ostrzalce (opis byl widoczny przed chwila)
                if (System.currentTimeMillis() - najechanoNaMiecz < 500) {
                    losuj();
                    klikniecie = System.currentTimeMillis();
                    kliknietyMiecz = podKursorem;
                }
            }));
    }

    // nazwa, enchanty i prawdziwy procent; bez trwalosci i "Kliknij..."
    private static String klucz(List<Text> lines) {
        return lines.stream()
                .map(Text::getString)
                .takeWhile(l -> !l.startsWith("Kiedy"))
                .filter(l -> !l.isBlank() && !l.contains("wylosowa") && !l.startsWith("Trwa"))
                .sorted()
                .collect(Collectors.joining("|"));
    }

    private void losuj() {
        numer++;
        if (numer % 2 == 1) {
            // nieparzyste: zwykle 16..40, rzadko (8%) 41..46
            fake = random.nextInt(100) < 92 ? 16 + random.nextInt(25)
                                            : 41 + random.nextInt(6);
        } else {
            // parzyste: -5..15
            fake = -5 + random.nextInt(21);
        }
    }

    // minus i 41+ czerwony, 0 bialy, 31-40 pomaranczowy, 1-30 zielony
    private static Formatting kolor(int p) {
        if (p < 0 || p >= 41) return Formatting.RED;
        if (p == 0) return Formatting.WHITE;
        if (p >= 31) return Formatting.GOLD;
        return Formatting.GREEN;
    }
}
