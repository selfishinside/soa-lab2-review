package ru.itmo.soa.workers.dto;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.List;
import ru.itmo.soa.workers.model.Color;
import ru.itmo.soa.workers.model.Country;
import ru.itmo.soa.workers.model.Position;
import ru.itmo.soa.workers.model.Status;

public class WorkerSearchRequestDto {

        @JsonSetter(nulls = Nulls.FAIL)
        @Positive
        @Max(Integer.MAX_VALUE)
        private Long id;

        @JsonSetter(nulls = Nulls.FAIL)
        @Size(max = 255)
        private String name;

        @JsonSetter(nulls = Nulls.FAIL)
        @Positive
        @Max(Integer.MAX_VALUE)
        private Long salaryMin;

        @JsonSetter(nulls = Nulls.FAIL)
        @Positive
        @Max(Integer.MAX_VALUE)
        private Long salaryMax;

        @JsonSetter(nulls = Nulls.FAIL)
        @Max(225)
        private Integer coordinatesXMin;

        @JsonSetter(nulls = Nulls.FAIL)
        @Max(225)
        private Integer coordinatesXMax;

        @JsonSetter(nulls = Nulls.FAIL)
        private Double coordinatesYMin;

        @JsonSetter(nulls = Nulls.FAIL)
        private Double coordinatesYMax;

        @JsonSetter(nulls = Nulls.FAIL, contentNulls = Nulls.FAIL)
        private List<@NotNull Position> position;

        @JsonSetter(nulls = Nulls.FAIL, contentNulls = Nulls.FAIL)
        private List<@NotNull Status> status;

        @JsonSetter(nulls = Nulls.FAIL)
        @Size(max = 255)
        private String personPassportID;

        @JsonSetter(nulls = Nulls.FAIL, contentNulls = Nulls.FAIL)
        private List<@NotNull Color> personEyeColor;

        @JsonSetter(nulls = Nulls.FAIL, contentNulls = Nulls.FAIL)
        private List<@NotNull Country> personNationality;

        @JsonSetter(nulls = Nulls.FAIL)
        private LocalDate creationDateFrom;

        @JsonSetter(nulls = Nulls.FAIL)
        private LocalDate creationDateTo;

        @JsonSetter(nulls = Nulls.FAIL)
        @Positive
        private Integer page;

        @JsonSetter(nulls = Nulls.FAIL)
        @Min(1)
        @Max(100)
        private Integer size;

        @JsonSetter(nulls = Nulls.FAIL, contentNulls = Nulls.FAIL)
        private List<@NotNull String> sort;

        public Long id() { return id; }
        public String name() { return name; }
        public Long salaryMin() { return salaryMin; }
        public Long salaryMax() { return salaryMax; }
        public Integer coordinatesXMin() { return coordinatesXMin; }
        public Integer coordinatesXMax() { return coordinatesXMax; }
        public Double coordinatesYMin() { return coordinatesYMin; }
        public Double coordinatesYMax() { return coordinatesYMax; }
        public List<Position> position() { return position; }
        public List<Status> status() { return status; }
        public String personPassportID() { return personPassportID; }
        public List<Color> personEyeColor() { return personEyeColor; }
        public List<Country> personNationality() { return personNationality; }
        public LocalDate creationDateFrom() { return creationDateFrom; }
        public LocalDate creationDateTo() { return creationDateTo; }
        public Integer page() { return page; }
        public Integer size() { return size; }
        public List<String> sort() { return sort; }
}