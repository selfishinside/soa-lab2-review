package ru.itmo.soa.hr.mapper;

import org.springframework.stereotype.Component;
import ru.itmo.soa.contracts.common.Coordinates;
import ru.itmo.soa.contracts.common.Person;
import ru.itmo.soa.contracts.common.Worker;
import ru.itmo.soa.hr.dto.WorkerDto;

import javax.xml.datatype.DatatypeFactory;

@Component
public final class SoapWorkerMapper {

    public Worker toSoap(WorkerDto dto) {
        Worker worker = new Worker();

        worker.setId(dto.id());
        worker.setName(dto.name());
        worker.setSalary(dto.salary());
        worker.setPosition(dto.position());
        worker.setStatus(dto.status());

        worker.setCreationDate(
                DatatypeFactory.newDefaultInstance()
                        .newXMLGregorianCalendar(dto.creationDate().toString())
        );

        Coordinates coordinates = new Coordinates();
        coordinates.setX(dto.coordinates().x());
        coordinates.setY(dto.coordinates().y());
        worker.setCoordinates(coordinates);

        if (dto.person() != null) {
            Person person = new Person();
            person.setPassportID(dto.person().passportID());
            person.setEyeColor(dto.person().eyeColor());
            person.setNationality(dto.person().nationality());

            worker.setPerson(person);
        }

        return worker;
    }
}
