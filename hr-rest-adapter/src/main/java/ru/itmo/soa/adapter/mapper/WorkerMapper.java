package ru.itmo.soa.adapter.mapper;

import org.springframework.stereotype.Component;
import ru.itmo.soa.adapter.dto.CoordinatesDto;
import ru.itmo.soa.adapter.dto.PersonDto;
import ru.itmo.soa.adapter.dto.WorkerDto;
import ru.itmo.soa.contracts.common.Worker;

import java.time.LocalDate;

@Component
public final class WorkerMapper {

    public WorkerDto toDto(Worker worker) {
        var coordinates = worker.getCoordinates();

        CoordinatesDto coordinatesDto = new CoordinatesDto(coordinates.getX(), coordinates.getY());

        PersonDto personDto = null;

        if (worker.getPerson() != null) {
            var person = worker.getPerson();

            personDto = new PersonDto(
                    person.getPassportID(),
                    person.getEyeColor(),
                    person.getNationality()
            );
        }

        var date = worker.getCreationDate();

        return new WorkerDto(
                worker.getId(),
                worker.getName(),
                coordinatesDto,
                LocalDate.of(
                        date.getYear(),
                        date.getMonth(),
                        date.getDay()
                ),
                worker.getSalary(),
                worker.getPosition(),
                worker.getStatus(),
                personDto
        );
    }
}
