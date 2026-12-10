package org.clyze.doop.common;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

public class PropertyProvider {
    private final Map<String, Properties> _properties;

    public PropertyProvider() {
        _properties = new HashMap<>();
    }

    /**
     * Adds a properties file from a properties entry inside an archive.
     *
     * @param stream     the InputStream of the properties entry
     * @param filePath   the path of the archive containing the
     *                   properties file
     */
    public void addProperties(InputStream stream, String filePath) throws IOException {
        Properties properties = new Properties();

        try {
            properties.load(stream);
        }
        catch (IOException exc) {
            properties.clear();
            properties.loadFromXML(stream);
        }
        catch (IllegalArgumentException exc) {
            // A malformed properties file (e.g. a bad \\uXXXX escape, as shipped
            // in some BouncyCastle jars) makes Properties.load throw an unchecked
            // IllegalArgumentException. Skip the bad file instead of aborting the
            // whole fact-generation run (preprocessing runs before, and outside
            // of, the tolerated per-method fact generation).
            System.err.println("WARNING: skipping malformed properties file in " + filePath + ": " + exc.getMessage());
            properties.clear();
        }
        finally {
            if(stream != null)
                stream.close();
        }

        _properties.put(filePath, properties);
    }

    /**
     * Adds a Spring Boot YAML configuration file (application.yml / application-*.yml) as
     * properties, flattened as Boot does (YamlPropertySourceLoader): nested keys joined with '.',
     * list items as key[i], scalars as their string values, null as "". A document activated
     * only for some profiles (spring.config.activate.on-profile, or the older spring.profiles)
     * is left out: it applies only when that profile is active.
     *
     * @param stream     the InputStream of the YAML entry
     * @param filePath   the archive!entry path of the file
     */
    public void addYamlProperties(InputStream stream, String filePath) throws IOException {
        Properties properties = new Properties();
        try {
            for (Object doc : new org.yaml.snakeyaml.Yaml().loadAll(stream)) {
                Properties docProps = new Properties();
                flattenYaml("", doc, docProps);
                if (docProps.containsKey("spring.config.activate.on-profile") || docProps.containsKey("spring.profiles"))
                    continue;
                properties.putAll(docProps);
            }
        } catch (RuntimeException exc) {
            System.err.println("WARNING: skipping malformed YAML file in " + filePath + ": " + exc.getMessage());
            properties.clear();
        } finally {
            if (stream != null)
                stream.close();
        }
        _properties.put(filePath, properties);
    }

    private static void flattenYaml(String prefix, Object node, Properties out) {
        if (node instanceof Map) {
            for (Map.Entry<?, ?> e : ((Map<?, ?>) node).entrySet()) {
                String k = String.valueOf(e.getKey());
                flattenYaml(prefix.isEmpty() ? k : prefix + "." + k, e.getValue(), out);
            }
        } else if (node instanceof java.util.List) {
            java.util.List<?> list = (java.util.List<?>) node;
            for (int i = 0; i < list.size(); i++)
                flattenYaml(prefix + "[" + i + "]", list.get(i), out);
        } else if (!prefix.isEmpty())
            out.setProperty(prefix, node == null ? "" : String.valueOf(node));
    }

    public Map<String, Properties> getProperties() {
        return _properties;
    }
}
