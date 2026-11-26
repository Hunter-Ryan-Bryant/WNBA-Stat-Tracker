package com.hunterbryant.wnbastats.sport;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Looks up the {@link SportModule} for a sport code. Built from every module bean in the
 * context, and fails at startup on duplicate or malformed codes.
 */
@Component
public class SportRegistry {

    private static final Pattern CODE_FORMAT = Pattern.compile("^[a-z0-9_]+$");

    private final Map<String, SportModule> modules;

    public SportRegistry(List<SportModule> modules) {
        Map<String, SportModule> byCode = new TreeMap<>();
        Set<String> duplicates = new HashSet<>();
        for (SportModule module : modules) {
            String code = module.sportCode();
            if (code == null || !CODE_FORMAT.matcher(code).matches()) {
                throw new IllegalStateException(
                        "Sport module " + module.getClass().getName() + " has an invalid sport code: " + code);
            }
            if (byCode.putIfAbsent(code, module) != null) {
                duplicates.add(code);
            }
        }
        if (!duplicates.isEmpty()) {
            throw new IllegalStateException("Multiple sport modules registered for: " + duplicates);
        }
        this.modules = Collections.unmodifiableMap(byCode);
    }

    public Optional<SportModule> find(String sportCode) {
        return Optional.ofNullable(modules.get(sportCode));
    }

    public SportModule require(String sportCode) {
        return find(sportCode).orElseThrow(() -> new UnknownSportException(sportCode));
    }

    public boolean supports(String sportCode) {
        return modules.containsKey(sportCode);
    }

    /** Registered sport codes, sorted. */
    public Set<String> sportCodes() {
        return modules.keySet();
    }
}
