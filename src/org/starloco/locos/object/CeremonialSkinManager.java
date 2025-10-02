package org.starloco.locos.object;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

public final class CeremonialSkinManager {
    private static final Logger logger = LoggerFactory.getLogger(CeremonialSkinManager.class);
    private static final String RESOURCE_PATH = "/ceremonial_items.txt";
    private static final Set<Integer> CEREMONIAL_TEMPLATES = new HashSet<>();

    static {
        loadCeremonialTemplates();
    }

    private CeremonialSkinManager() {
    }

    private static void loadCeremonialTemplates() {
        try (InputStream inputStream = CeremonialSkinManager.class.getResourceAsStream(RESOURCE_PATH)) {
            if (inputStream == null) {
                logger.warn("Unable to locate ceremonial skin resource at {}", RESOURCE_PATH);
                return;
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {
                reader.lines()
                        .map(String::trim)
                        .filter(line -> !line.isEmpty() && !line.startsWith("#"))
                        .forEach(line -> {
                            try {
                                CEREMONIAL_TEMPLATES.add(Integer.parseInt(line));
                            } catch (NumberFormatException e) {
                                logger.warn("Ignoring invalid ceremonial template id: {}", line);
                            }
                        });
            }
        } catch (IOException e) {
            logger.error("Failed to load ceremonial skin templates", e);
        }
    }

    public static boolean isCeremonial(int templateId) {
        return CEREMONIAL_TEMPLATES.contains(templateId);
    }

    public static Set<Integer> getCeremonialTemplates() {
        return Collections.unmodifiableSet(CEREMONIAL_TEMPLATES);
    }
}
