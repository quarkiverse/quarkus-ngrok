package io.quarkiverse.ngrok.deployment;

import static io.quarkiverse.ngrok.deployment.ForwardedConfigBuilderCustomizer.ALLOWED_HOSTS;
import static io.quarkiverse.ngrok.deployment.ForwardedConfigBuilderCustomizer.REQUIRE_LOCALHOST;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import io.smallrye.config.PropertiesConfigSource;
import io.smallrye.config.SmallRyeConfig;
import io.smallrye.config.SmallRyeConfigBuilder;

class ForwardedConfigBuilderCustomizerTest {

    private static SmallRyeConfig config(String profile, String... keyValues) {
        Map<String, String> properties = new HashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            properties.put(keyValues[i], keyValues[i + 1]);
        }
        SmallRyeConfigBuilder builder = new SmallRyeConfigBuilder()
                .withProfile(profile)
                .withSources(new PropertiesConfigSource(properties, "application.properties", 250));
        new ForwardedConfigBuilderCustomizer().configBuilder(builder);
        return builder.build();
    }

    private static Optional<String> value(SmallRyeConfig config, String name) {
        return config.getOptionalValue(name, String.class);
    }

    @Test
    void enablesProxyAddressForwarding() {
        assertEquals(Optional.of("true"), value(config("dev"), "quarkus.http.proxy.proxy-address-forwarding"));
    }

    @Test
    void randomDomainTurnsTheLocalhostRequirementOff() {
        SmallRyeConfig config = config("dev");
        assertEquals(Optional.of("false"), value(config, REQUIRE_LOCALHOST));
        assertTrue(value(config, ALLOWED_HOSTS).isEmpty());
    }

    @Test
    void knownDomainIsAllowedNextToTheLocalhostNames() {
        SmallRyeConfig config = config("dev", "quarkus.ngrok.domain", "my-app.ngrok-free.app");
        assertEquals(Optional.of("localhost,127.0.0.1,[::1],my-app.ngrok-free.app"), value(config, ALLOWED_HOSTS));
        assertTrue(value(config, REQUIRE_LOCALHOST).isEmpty());
    }

    @Test
    void profileSpecificDomain() {
        SmallRyeConfig config = config("dev", "%dev.quarkus.ngrok.domain", "my-app.ngrok-free.app");
        assertEquals(Optional.of("localhost,127.0.0.1,[::1],my-app.ngrok-free.app"), value(config, ALLOWED_HOSTS));
    }

    @Test
    void userAllowedHostsWin() {
        // a default require-localhost next to user allowed-hosts would make the two settings conflict
        SmallRyeConfig config = config("dev", ALLOWED_HOSTS, "example.com", "quarkus.ngrok.domain", "my-app.ngrok-free.app");
        assertEquals(Optional.of("example.com"), value(config, ALLOWED_HOSTS));
        assertTrue(value(config, REQUIRE_LOCALHOST).isEmpty());
    }

    @Test
    void userRequireLocalhostWins() {
        SmallRyeConfig config = config("dev", "%dev." + REQUIRE_LOCALHOST, "true", "quarkus.ngrok.domain",
                "my-app.ngrok-free.app");
        assertEquals(Optional.of("true"), value(config, REQUIRE_LOCALHOST));
        assertTrue(value(config, ALLOWED_HOSTS).isEmpty());
    }

    @Test
    void nothingWhenNgrokIsDisabled() {
        SmallRyeConfig config = config("dev", "quarkus.ngrok.enabled", "false");
        assertTrue(value(config, REQUIRE_LOCALHOST).isEmpty());
        assertTrue(value(config, ALLOWED_HOSTS).isEmpty());
    }
}
