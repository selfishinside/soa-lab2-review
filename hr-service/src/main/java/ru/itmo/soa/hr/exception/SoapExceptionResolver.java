package ru.itmo.soa.hr.exception;

import org.springframework.core.Ordered;
import org.springframework.oxm.jaxb.Jaxb2Marshaller;
import org.springframework.stereotype.Component;
import org.springframework.ws.soap.SoapFault;
import org.springframework.ws.soap.server.endpoint.AbstractSoapFaultDefinitionExceptionResolver;
import org.springframework.ws.soap.server.endpoint.SoapFaultDefinition;
import ru.itmo.soa.contracts.common.ServiceFault;

import java.util.logging.Level;
import java.util.logging.Logger;

@Component
public final class SoapExceptionResolver
        extends AbstractSoapFaultDefinitionExceptionResolver {

    private static final Logger LOG =
            Logger.getLogger(SoapExceptionResolver.class.getName());

    private final Jaxb2Marshaller marshaller;

    public SoapExceptionResolver(Jaxb2Marshaller marshaller) {
        this.marshaller = marshaller;
        setOrder(Ordered.HIGHEST_PRECEDENCE);
    }

    @Override
    protected SoapFaultDefinition getFaultDefinition(
            Object endpoint,
            Exception exception
    ) {
        SoapFaultDefinition definition = new SoapFaultDefinition();

        if (exception instanceof ApiException apiException) {
            int status = apiException.getStatus();

            definition.setFaultCode(
                    status >= 400 && status < 500
                            ? SoapFaultDefinition.CLIENT
                            : SoapFaultDefinition.SERVER
            );

            definition.setFaultStringOrReason(apiException.getMessage());

        } else {
            definition.setFaultCode(SoapFaultDefinition.SERVER);
            definition.setFaultStringOrReason("Internal server error");
        }

        return definition;
    }

    @Override
    protected void customizeFault(
            Object endpoint,
            Exception exception,
            SoapFault fault
    ) {
        ServiceFault detail = new ServiceFault();

        if (exception instanceof ApiException apiException) {
            detail.setStatus(apiException.getStatus());
            detail.setMessage(apiException.getMessage());

        } else {
            LOG.log(Level.SEVERE, "Unhandled HR service error", exception);

            detail.setStatus(500);
            detail.setMessage("Internal server error");
        }

        marshaller.marshal(
                detail,
                fault.addFaultDetail().getResult()
        );
    }
}