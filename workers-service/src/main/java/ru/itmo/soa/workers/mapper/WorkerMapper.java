package ru.itmo.soa.workers.mapper;

import ru.itmo.soa.workers.dto.CoordinatesDto;
import ru.itmo.soa.workers.dto.PersonDto;
import ru.itmo.soa.workers.dto.WorkerRequestDto;
import ru.itmo.soa.workers.dto.WorkerResponseDto;
import ru.itmo.soa.workers.model.CoordinatesEmbeddable;
import ru.itmo.soa.workers.model.PersonEmbeddable;
import ru.itmo.soa.workers.model.WorkerEntity;

public final class WorkerMapper {

    private WorkerMapper() {
    }

    public static WorkerEntity toEntity(WorkerRequestDto request) {
        CoordinatesEmbeddable coordinates = new CoordinatesEmbeddable(
                request.coordinates().x(),
                request.coordinates().y()
        );

        PersonEmbeddable person = request.person() == null
                ? null
                : new PersonEmbeddable(
                request.person().passportID(),
                request.person().eyeColor(),
                request.person().nationality()
        );

        WorkerEntity worker = new WorkerEntity();
        worker.setName(request.name());
        worker.setCoordinates(coordinates);
        worker.setSalary(request.salary());
        worker.setPosition(request.position());
        worker.setStatus(request.status());
        worker.setPerson(person);
        return worker;
    }

    public static WorkerResponseDto toDto(WorkerEntity worker) {
        CoordinatesDto coordinates = new CoordinatesDto(
                worker.getCoordinates().getX(),
                worker.getCoordinates().getY()
        );

        PersonDto person = worker.getPerson() == null
                || worker.getPerson().getPassportID() == null
                ? null
                : new PersonDto(
                worker.getPerson().getPassportID(),
                worker.getPerson().getEyeColor(),
                worker.getPerson().getNationality()
        );

        return new WorkerResponseDto(
                worker.getId(),
                worker.getName(),
                coordinates,
                worker.getCreationDate(),
                worker.getSalary(),
                worker.getPosition(),
                worker.getStatus(),
                person
        );
    }
}
