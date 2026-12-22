package com.azuriom.azlink.common.integrations;

import com.azuriom.azlink.common.AzLinkPlugin;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.skinsrestorer.api.SkinsRestorer;
import net.skinsrestorer.api.SkinsRestorerProvider;
import net.skinsrestorer.api.connections.model.MineSkinResponse;
import net.skinsrestorer.api.exception.DataRequestException;
import net.skinsrestorer.api.exception.MineSkinException;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

public class BaseSkinsRestorer<P> {

    private static final int CONNECT_TIMEOUT = 5000;
    private static final int READ_TIMEOUT = 5000;

    private final Class<P> playerClass;
    protected final AzLinkPlugin plugin;

    public BaseSkinsRestorer(AzLinkPlugin plugin, Class<P> playerClass) {
        this.plugin = plugin;
        this.playerClass = playerClass;

        this.plugin.getLogger().info("SkinsRestorer integration enabled.");
    }

    protected void handleJoin(String playerName, P player) {
        String baseUrl = this.plugin.getConfig().getSiteUrl();

        if (baseUrl == null || baseUrl.isEmpty()) {
            return;
        }

        this.plugin.getScheduler().executeAsync(() -> {
            try {
                String encodedName = URLEncoder.encode(playerName, StandardCharsets.UTF_8)
                        .replace("+", "%20");
                String profileUrl = trimTrailingSlash(baseUrl)
                        + "/api/skin-api/profile/" + encodedName;

                if (!hasCustomSkin(profileUrl)) {
                    return;
                }

                String skinUrl = trimTrailingSlash(baseUrl)
                        + "/api/skin-api/skins/" + encodedName;
                SkinsRestorer skins = SkinsRestorerProvider.get();
                MineSkinResponse response = skins.getMineSkinAPI().genSkin(skinUrl, null);

                scheduleApply(player, () ->
                        skins.getSkinApplier(this.playerClass).applySkin(player, response.getProperty()));
            } catch (DataRequestException | MineSkinException | IOException | IllegalStateException e) {
                this.plugin.getLogger().warn("Unable to apply website skin for " + playerName + ": " + e.getMessage());
            }
        });
    }

    /**
     * Checks the SkinAPI profile before downloading a skin. A default profile
     * means the player has not selected/uploaded a website skin.
     */
    private boolean hasCustomSkin(String profileUrl) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) URI.create(profileUrl).toURL().openConnection();
        connection.setRequestMethod("GET");
        connection.setUseCaches(false);
        connection.setConnectTimeout(CONNECT_TIMEOUT);
        connection.setReadTimeout(READ_TIMEOUT);
        connection.setRequestProperty("Accept", "application/json");
        connection.setRequestProperty("User-Agent", "AzLink SkinAPI integration");

        try {
            int status = connection.getResponseCode();

            if (status == HttpURLConnection.HTTP_NOT_FOUND) {
                return false;
            }

            if (status < 200 || status >= 300) {
                throw new IOException("SkinAPI profile returned HTTP " + status);
            }

            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
                JsonObject profile = JsonParser.parseReader(reader).getAsJsonObject();
                JsonObject skin = profile.getAsJsonObject("skin");

                // Fail closed: never replace the Minecraft account skin if the
                // profile response is incomplete or does not expose this flag.
                if (skin == null || !skin.has("default") || skin.get("default").isJsonNull()) {
                    this.plugin.getLogger().warn("SkinAPI profile for a player is missing skin.default; keeping the Minecraft skin.");
                    return false;
                }

                return !skin.get("default").getAsBoolean();
            }
        } finally {
            connection.disconnect();
        }
    }

    /**
     * Platform integrations can override this to schedule on the player's
     * owning entity thread (required by Folia).
     */
    protected void scheduleApply(P player, Runnable task) {
        this.plugin.getScheduler().executeSync(task);
    }

    private static String trimTrailingSlash(String url) {
        int end = url.length();

        while (end > 0 && url.charAt(end - 1) == '/') {
            end--;
        }

        return url.substring(0, end);
    }
}
