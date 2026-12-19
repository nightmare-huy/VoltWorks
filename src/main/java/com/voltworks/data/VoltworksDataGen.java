package com.voltworks.data;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraftforge.data.event.GatherDataEvent;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Data-driven DataGen provider. The manifest is produced by scripts/generate_assets.py
 * and contains blockstates, models, recipes, loot tables, tags, lang and worldgen JSON.
 */
public final class VoltworksDataGen implements DataProvider {
    private static final String MANIFEST = "/voltworks/datagen_manifest.json";
    private final Path output;

    public VoltworksDataGen(Path output) {
        this.output = output.toAbsolutePath().normalize();
    }

    public static void gatherData(GatherDataEvent event) {
        Path output = event.getGenerator().getPackOutput().getOutputFolder();
        event.getGenerator().addProvider(true, new VoltworksDataGen(output));
    }

    @Override
    public CompletableFuture<?> run(CachedOutput cache) {
        try (InputStream stream = VoltworksDataGen.class.getResourceAsStream(MANIFEST)) {
            if (stream == null) {
                return CompletableFuture.failedFuture(new IllegalStateException("Missing " + MANIFEST));
            }
            JsonObject manifest = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8))
                    .getAsJsonObject();
            List<CompletableFuture<?>> writes = new ArrayList<>();
            for (Map.Entry<String, com.google.gson.JsonElement> entry : manifest.getAsJsonObject("files").entrySet()) {
                Path destination = output.resolve(entry.getKey()).normalize();
                if (!destination.startsWith(output)) {
                    return CompletableFuture.failedFuture(new IllegalArgumentException("Unsafe data path: " + entry.getKey()));
                }
                writes.add(DataProvider.saveStable(cache, entry.getValue(), destination));
            }
            return CompletableFuture.allOf(writes.toArray(CompletableFuture[]::new));
        } catch (Exception exception) {
            return CompletableFuture.failedFuture(exception);
        }
    }

    @Override
    public String getName() {
        return "Voltworks data";
    }
}
