package ru.itmo.soa.hr.exception;

import org.springframework.oxm.XmlMappingException;
import org.springframework.oxm.jaxb.Jaxb2Marshaller;
import org.springframework.stereotype.Component;
import org.springframework.ws.WebServiceMessage;
import org.springframework.ws.client.core.FaultMessageResolver;
import org.springframework.ws.soap.SoapMessage;
import ru.itmo.soa.contracts.common.ServiceFault;

import javax.xml.namespace.QName;

@Component
public final class WorkersSoapFaultResolver implements FaultMessageResolver {

    private static final QName SERVICE_FAULT =
            new QName("urn:soa:common:v1", "ServiceFault");

    private final Jaxb2Marshaller marshaller;

    public WorkersSoapFaultResolver(Jaxb2Marshaller marshaller) {
        this.marshaller = marshaller;
    }

    @Override
    public void resolveFault(WebServiceMessage message) {
        if (!(message instanceof SoapMessage soapMessage)) {
            throw unavailable();
        }

        var fault = soapMessage.getSoapBody().getFault();

        if (fault == null) {
            throw unavailable();
        }

        var detail = fault.getFaultDetail();

        if (detail != null) {
            var entries = detail.getDetailEntries();

            while (entries.hasNext()) {
                var entry = entries.next();

                if (SERVICE_FAULT.equals(entry.getName())) {
                    try {
                        Object decoded = marshaller.unmarshal(
                                entry.getSource()
                        );

                        if (decoded instanceof ServiceFault serviceFault) {
                            throw new ApiException(
                                    serviceFault.getStatus(),
                                    serviceFault.getMessage()
                            );
                        }
                    } catch (XmlMappingException exception) {
                        throw unavailable();
                    }
                }
            }
        }

        throw unavailable();
    }

    private static ApiException unavailable() {
        return new ApiException(
                503,
                "Workers service unavailable"
        );
    }
}