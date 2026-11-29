package es.uclm.esi.iso2.server.reports.persistence;

import es.uclm.esi.iso2.common.reports.domain.Addendum;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Keeps the addenda in memory (D-030), so they are lost when the program closes. */
public class InMemoryAddendumRepository implements IAddendumRepository {
    private final Map<String, Addendum> addenda = new LinkedHashMap<>();

    @Override
    public Addendum findById(String addendumId) {
        return addenda.get(addendumId);
    }

    @Override
    public List<Addendum> findByReport(String reportId) {
        return addenda.values().stream()
                .filter(addendum -> Objects.equals(addendum.getReportId(), reportId))
                .toList();
    }

    @Override
    public List<Addendum> findAll() {
        return List.copyOf(addenda.values());
    }

    @Override
    public void save(Addendum addendum) {
        addenda.put(addendum.getAddendumId(), addendum);
    }
}
