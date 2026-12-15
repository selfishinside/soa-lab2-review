package ru.itmo.soa.workers.service.search;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.Comparator;
import java.util.List;
import jakarta.validation.Validator;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Supplier;
import ru.itmo.soa.workers.exception.ApiException;
import ru.itmo.soa.workers.dto.PageResponseDto;
import ru.itmo.soa.workers.dto.WorkerResponseDto;
import ru.itmo.soa.workers.dto.WorkerSearchRequestDto;

@ApplicationScoped
public class WorkerSearchEngine {

    @Inject
    private Validator validator;

    private static final Set<String> SORT_FIELDS = Set.of(
            "id",
            "name",
            "coordinates.x",
            "coordinates.y",
            "creationDate",
            "salary",
            "position",
            "status",
            "person.passportID",
            "person.eyeColor",
            "person.nationality"
    );

    public PageResponseDto<WorkerResponseDto> search(
            WorkerSearchRequestDto criteria,
            Supplier<List<WorkerResponseDto>> source
    ) {
        validate(criteria);

        return apply(criteria, source.get());
    }

    private static PageResponseDto<WorkerResponseDto> apply(
            WorkerSearchRequestDto criteria,
            List<WorkerResponseDto> workers
    ) {
        int page = criteria.page() == null ? 1 : criteria.page();
        int size = criteria.size() == null ? 20 : criteria.size();

        List<WorkerResponseDto> matches = workers.stream()
                .filter(worker -> matches(worker, criteria))
                .sorted(comparator(criteria.sort()))
                .toList();

        long offset = ((long) page - 1) * size;
        List<WorkerResponseDto> content = matches.stream()
                .skip(offset)
                .limit(size)
                .toList();

        long totalElements = matches.size();
        long totalPages = (totalElements + size - 1) / size;
        return new PageResponseDto<>(
                page,
                size,
                totalElements,
                totalPages,
                content
        );
    }

    private static boolean matches(
            WorkerResponseDto worker,
            WorkerSearchRequestDto filter
    ) {
        if (filter.id() != null && !filter.id().equals(worker.id())) {
            return false;
        }
        if (filter.name() != null && !worker.name().contains(filter.name())) {
            return false;
        }
        if (!inside(worker.salary(), filter.salaryMin(), filter.salaryMax())) {
            return false;
        }
        if (!inside(worker.coordinates().x(), filter.coordinatesXMin(), filter.coordinatesXMax())) {
            return false;
        }
        if (!inside(worker.coordinates().y(), filter.coordinatesYMin(), filter.coordinatesYMax())) {
            return false;
        }
        if (!inside(worker.creationDate(), filter.creationDateFrom(), filter.creationDateTo())) {
            return false;
        }
        if (!matchesArray(worker.position(), filter.position())) {
            return false;
        }
        if (!matchesArray(worker.status(), filter.status())) {
            return false;
        }

        if (filter.personPassportID() != null
                && (worker.person() == null
                || !filter.personPassportID().equals(worker.person().passportID()))) {
            return false;
        }
        if (!matchesArray(
                worker.person() == null ? null : worker.person().eyeColor(),
                filter.personEyeColor()
        )) {
            return false;
        }
        return matchesArray(
                worker.person() == null ? null : worker.person().nationality(),
                filter.personNationality()
        );
    }

    private static <T extends Comparable<T>> boolean inside(T value, T minimum, T maximum) {
        return (minimum == null || value.compareTo(minimum) >= 0)
                && (maximum == null || value.compareTo(maximum) <= 0);
    }

    private static <T> boolean matchesArray(T value, List<T> allowed) {
        return allowed == null
                || allowed.isEmpty()
                || (value != null && allowed.contains(value));
    }

    private static Comparator<WorkerResponseDto> comparator(List<String> sort) {
        return (first, second) -> {
            if (sort != null) {
                for (String specification : sort) {
                    int result = compare(first, second, specification);
                    if (result != 0) {
                        return result;
                    }
                }
            }
            return first.id().compareTo(second.id());
        };
    }

    private static int compare(
            WorkerResponseDto first,
            WorkerResponseDto second,
            String specification
    ) {
        boolean descending = specification.startsWith("-");
        String field = descending ? specification.substring(1) : specification;

        Comparable<?> firstValue = fieldValue(first, field);
        Comparable<?> secondValue = fieldValue(second, field);
        int result = compareNullable(firstValue, secondValue);
        return descending && firstValue != null && secondValue != null ? -result : result;
    }

    private static Comparable<?> fieldValue(WorkerResponseDto worker, String field) {
        return switch (field) {
            case "id" -> worker.id();
            case "name" -> worker.name();
            case "coordinates.x" -> worker.coordinates().x();
            case "coordinates.y" -> worker.coordinates().y();
            case "creationDate" -> worker.creationDate();
            case "salary" -> worker.salary();
            case "position" -> worker.position();
            case "status" -> worker.status();
            case "person.passportID" -> worker.person() == null
                    ? null
                    : worker.person().passportID();
            case "person.eyeColor" -> worker.person() == null
                    ? null
                    : worker.person().eyeColor();
            case "person.nationality" -> worker.person() == null
                    ? null
                    : worker.person().nationality();
            default -> throw new IllegalStateException("Unsupported sort field: " + field);
        };
    }

    private void validate(WorkerSearchRequestDto criteria) {
        if (criteria == null) {
            throw new ApiException(400, "Missing search criteria");
        }

        var violations = validator.validate(criteria);

        if (!violations.isEmpty()) {
            var violation = violations.iterator().next();

            throw new ApiException(
                    400,
                    violation.getPropertyPath() + ": "
                            + violation.getMessage()
            );
        }

        requireRange(criteria.salaryMin(), criteria.salaryMax(), "salary");

        requireRange(
                criteria.coordinatesXMin(),
                criteria.coordinatesXMax(),
                "coordinates.x"
        );

        requireRange(
                criteria.coordinatesYMin(),
                criteria.coordinatesYMax(),
                "coordinates.y"
        );

        requireRange(
                criteria.creationDateFrom(),
                criteria.creationDateTo(),
                "creationDate"
        );

        if ((criteria.coordinatesYMin() != null
                && !Double.isFinite(criteria.coordinatesYMin()))
                || (criteria.coordinatesYMax() != null
                && !Double.isFinite(criteria.coordinatesYMax()))) {
            throw new ApiException(400, "Invalid coordinates.y range");
        }

        validateSort(criteria.sort());
    }

    private static <T extends Comparable<T>> void requireRange(
            T minimum,
            T maximum,
            String field
    ) {
        if (minimum != null
                && maximum != null
                && minimum.compareTo(maximum) > 0) {
            throw new ApiException(400, "Invalid range: " + field);
        }
    }

    private static void validateSort(List<String> sort) {
        if (sort == null) {
            return;
        }

        Set<String> usedFields = new HashSet<>();

        for (String specification : sort) {
            String field = specification.startsWith("-")
                    ? specification.substring(1)
                    : specification;

            if (!SORT_FIELDS.contains(field)) {
                throw new ApiException(
                        400,
                        "Invalid sort field: " + specification
                );
            }

            if (!usedFields.add(field)) {
                throw new ApiException(
                        400,
                        "Repeated sort field: " + field
                );
            }
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static int compareNullable(Comparable first, Comparable second) {
        if (first == null || second == null) {
            if (first == second) {
                return 0;
            }
            return first == null ? 1 : -1;
        }
        return first.compareTo(second);
    }
}
