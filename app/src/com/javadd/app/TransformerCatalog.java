package com.javadd.app;

import android.content.Context;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Reads the transformer list shipped in {@code assets/transformers.txt}, generated from the engine
 * sources so the app and the engine cannot drift apart.
 */
public final class TransformerCatalog {

    public static final class Item {
        public final String className;
        public final String group;
        public final String label;

        Item(String className, String group, String label) {
            this.className = className;
            this.group = group;
            this.label = label;
        }
    }

    private TransformerCatalog() {
    }

    public static List<Item> load(Context context) {
        List<Item> items = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                context.getAssets().open("transformers.txt"), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                String[] parts = line.split("\\|");
                if (parts.length < 3) {
                    continue;
                }
                items.add(new Item(parts[0], parts[1], parts[2]));
            }
        } catch (IOException ignored) {
            // an empty list simply means no transformer can be picked
        }
        return items;
    }
}
