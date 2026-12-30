package client.demo;

import client.model.LoadPreview;
import client.model.ResourceItem;
import client.model.ResourceKind;
import client.model.Stations;
import client.model.UserAccount;
import client.model.UserRole;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads an initial-data file (CSV with a header row, or a JSON list of flat objects) and checks every row. */
final class DataFileReader {

    /** One JSON object without nested objects. A quoted text may contain braces and escaped quotes. */
    private static final Pattern JSON_OBJECT = Pattern.compile("\\{((?:[^{}\"]|\"(?:[^\"\\\\]|\\\\.)*\")*)}");
    private static final Pattern JSON_FIELD =
            Pattern.compile("\"((?:[^\"\\\\]|\\\\.)*)\"\\s*:\\s*(?:\"((?:[^\"\\\\]|\\\\.)*)\"|null|[\\w.+-]+)");

    private final List<ResourceItem> resources;
    private final List<UserAccount> users;

    DataFileReader(List<ResourceItem> resources, List<UserAccount> users) {
        this.resources = resources;
        this.users = users;
    }

    LoadPreview read(String fileName, String content) {
        String text = content.startsWith("\uFEFF") ? content.substring(1) : content;
        Map<Integer, Map<String, String>> rows = fileName.toLowerCase(Locale.ROOT).endsWith(".json")
                ? readJson(text) : readCsv(text);
        if (rows == null) {
            return new LoadPreview(fileName, false, List.of());
        }
        return new LoadPreview(fileName, true, check(rows));
    }

    /** Line number to the values by column name, or null when the file cannot be read. */
    private static Map<Integer, Map<String, String>> readCsv(String text) {
        String[] lines = text.split("\\R");
        List<String> header = Arrays.stream(lines[0].split(",")).map(h -> h.trim().toLowerCase(Locale.ROOT)).toList();
        if (!header.containsAll(List.of("kind", "name", "type"))) {
            return null;
        }
        Map<Integer, Map<String, String>> rows = new java.util.TreeMap<>();
        for (int i = 1; i < lines.length; i++) {
            if (lines[i].isBlank()) {
                continue;
            }
            String[] cells = lines[i].split(",", -1);
            Map<String, String> values = new HashMap<>();
            for (int c = 0; c < Math.min(cells.length, header.size()); c++) {
                values.put(header.get(c), cells[c].trim());
            }
            rows.put(i + 1, values);
        }
        return rows;
    }

    private static Map<Integer, Map<String, String>> readJson(String text) {
        String trimmed = text.trim();
        if (!trimmed.startsWith("[") || !trimmed.endsWith("]")) {
            return null;
        }
        // What is left after removing the objects must be only commas and spaces.
        String inside = trimmed.substring(1, trimmed.length() - 1);
        if (!JSON_OBJECT.matcher(inside).replaceAll("").replace(",", "").isBlank()) {
            return null;
        }
        Map<Integer, Map<String, String>> rows = new java.util.TreeMap<>();
        Matcher object = JSON_OBJECT.matcher(inside);
        while (object.find()) {
            Map<String, String> values = new HashMap<>();
            Matcher field = JSON_FIELD.matcher(object.group(1));
            while (field.find()) {
                String value = field.group(2) == null ? "" : field.group(2).replaceAll("\\\\([\"\\\\/])", "$1");
                values.put(field.group(1).toLowerCase(Locale.ROOT), value.trim());
            }
            rows.put(rows.size() + 1, values);
        }
        return rows;
    }

    private List<LoadPreview.Row> check(Map<Integer, Map<String, String>> rows) {
        List<LoadPreview.Row> result = new ArrayList<>();
        Set<String> seenNames = new HashSet<>();
        Set<String> seenUsernames = new HashSet<>();
        Set<String> seenAccounts = new HashSet<>();
        Map<String, ResourceKind> crew = new HashMap<>();
        resources.stream().filter(ResourceItem::isCrew).forEach(r -> crew.put(r.getName(), r.getKind()));

        rows.forEach((line, values) -> {
            String kind = values.getOrDefault("kind", "").toLowerCase(Locale.ROOT);
            String name = values.getOrDefault("name", "");
            String type = values.getOrDefault("type", "");
            String station = values.getOrDefault("station", "");
            String username = values.getOrDefault("username", "").toLowerCase(Locale.ROOT);

            String error;
            if (!List.of("crew", "equipment", "user").contains(kind)) {
                error = "Kind must be crew, equipment or user";
            } else if (name.isEmpty()) {
                error = "Name is missing";
            } else if (kind.equals("user")) {
                error = checkUser(name, type, username, crew);
                if (error.isEmpty() && !seenUsernames.add(username)) {
                    error = "This user name is taken";
                } else if (error.isEmpty() && findRole(type).needsTeamMember() && !seenAccounts.add(name)) {
                    error = "This team member already has an account";
                }
            } else {
                error = checkResource(kind.equals("crew"), name, type, station);
                if (error.isEmpty() && !seenNames.add(name)) {
                    error = "Already in the system or repeated in the file";
                } else if (error.isEmpty() && kind.equals("crew")) {
                    crew.put(name, findKind(type, true));
                }
            }
            result.add(new LoadPreview.Row(line, kind, name, type, station, username, error));
        });
        return result;
    }

    private String checkUser(String name, String type, String username, Map<String, ResourceKind> crew) {
        UserRole role = findRole(type);
        if (role == null) {
            return "Unknown role “" + type + "”";
        }
        if (!username.matches("[a-z0-9]+")) {
            return "User name must contain letters and digits only";
        }
        if (users.stream().anyMatch(u -> u.getUsername().equals(username))) {
            return "This user name is taken";
        }
        if (role.needsTeamMember()) {
            ResourceKind kind = crew.get(name);
            if (kind == null || (kind == ResourceKind.FIELD_COMMANDER) != (role == UserRole.FIELD_COMMANDER)) {
                return "No matching team member with this name";
            }
            if (users.stream().anyMatch(u -> u.getTeamMember() != null && u.getTeamMember().getName().equals(name))) {
                return "This team member already has an account";
            }
        }
        return "";
    }

    private String checkResource(boolean crew, String name, String type, String station) {
        if (findKind(type, crew) == null) {
            return "Unknown type “" + type + "”";
        }
        if (!Stations.all().contains(station)) {
            return "Unknown station “" + station + "”";
        }
        return resources.stream().anyMatch(r -> r.getName().equals(name))
                ? "Already in the system or repeated in the file" : "";
    }

    static ResourceKind findKind(String label, boolean crew) {
        return ResourceKind.of(crew).stream().filter(k -> k.getLabel().equals(label)).findFirst().orElse(null);
    }

    static UserRole findRole(String label) {
        return Arrays.stream(UserRole.values()).filter(r -> r.getLabel().equals(label)).findFirst().orElse(null);
    }
}
