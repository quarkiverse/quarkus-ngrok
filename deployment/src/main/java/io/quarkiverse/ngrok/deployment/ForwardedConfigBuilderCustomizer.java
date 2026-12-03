package io.quarkiverse.ngrok.deployment;

import java.util.List;
import java.util.Map;
import java.util.OptionalInt;

import org.eclipse.microprofile.config.spi.ConfigSource;

import io.smallrye.config.ConfigSourceContext;
import io.smallrye.config.ConfigSourceFactory;
import io.smallrye.config.ConfigValue;
import io.smallrye.config.PropertiesConfigSource;
import io.smallrye.config.SmallRyeConfigBuilder;
import io.smallrye.config.SmallRyeConfigBuilderCustomizer;

/**
 * Defaults that make the application reachable through the ngrok tunnel. They use a priority of 50 to make sure that they
 * are overridable by any of the standard methods.
 */
public class ForwardedConfigBuilderCustomizer implements SmallRyeConfigBuilderCustomizer {

    static final String NAME = "quarkus-ngrok";
    static final int ORDINAL = 50;

    static final String ENABLED = "quarkus.ngrok.enabled";
    static final String DOMAIN = "quarkus.ngrok.domain";
    static final String ALLOWED_HOSTS = "quarkus.http.host-validation.allowed-hosts";
    static final String REQUIRE_LOCALHOST = "quarkus.http.host-validation.require-localhost";
    /** The host names Quarkus accepts by default when it listens on localhost. */
    static final String LOCAL_HOSTS = "localhost,127.0.0.1,[::1]";

    @Override
    public void configBuilder(SmallRyeConfigBuilder builder) {
        builder.withSources(
                new PropertiesConfigSource(Map.of("quarkus.http.proxy.proxy-address-forwarding", "true"), NAME, ORDINAL));
        builder.withSources(new HostValidationConfigSourceFactory());
    }

    /**
     * Quarkus validates the HTTP Host header when it listens on localhost (DNS rebinding protection) and then only accepts
     * localhost names, while ngrok forwards the public host of the tunnel: every request through the tunnel would be
     * rejected with 400. Unless the application configures the host validation itself, allow the ngrok domain (when
     * known) or turn the localhost requirement off (a random ngrok domain is only known once ngrok has started).
     */
    static class HostValidationConfigSourceFactory implements ConfigSourceFactory {

        @Override
        public Iterable<ConfigSource> getConfigSources(ConfigSourceContext context) {
            // allowed-hosts and require-localhost=true are mutually exclusive: never add one next to a user setting
            if ("false".equalsIgnoreCase(value(context, ENABLED))
                    || value(context, ALLOWED_HOSTS) != null || value(context, REQUIRE_LOCALHOST) != null) {
                return List.of();
            }
            String domain = value(context, DOMAIN);
            Map<String, String> properties = domain == null
                    ? Map.of(REQUIRE_LOCALHOST, "false")
                    : Map.of(ALLOWED_HOSTS, LOCAL_HOSTS + "," + domain);
            return List.of(new PropertiesConfigSource(properties, NAME + "-host-validation", ORDINAL));
        }

        @Override
        public OptionalInt getPriority() {
            return OptionalInt.of(ORDINAL);
        }

        private static String value(ConfigSourceContext context, String name) {
            ConfigValue value = context.getValue(name);
            return value == null || value.getValue() == null || value.getValue().isBlank() ? null : value.getValue().strip();
        }
    }
}
