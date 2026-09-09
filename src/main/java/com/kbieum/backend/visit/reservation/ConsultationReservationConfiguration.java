package com.kbieum.backend.visit.reservation;

import com.kbieum.backend.contract.action.ActionHandler;
import com.kbieum.backend.contract.action.ActionId;
import com.kbieum.backend.contract.port.HomeLocationPort;
import com.kbieum.backend.contract.port.ReservationDraftPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class ConsultationReservationConfiguration {

    @Bean
    ActionHandler productConsultationReservationHandler(
            HomeLocationPort homeLocationPort,
            ReservationDraftPort reservationDraftPort
    ) {
        return handler(ActionId.FIN_08_CONSULT_PRODUCT, homeLocationPort, reservationDraftPort);
    }

    @Bean
    ActionHandler loanConsultationReservationHandler(
            HomeLocationPort homeLocationPort,
            ReservationDraftPort reservationDraftPort
    ) {
        return handler(ActionId.FIN_09_CONSULT_LOAN, homeLocationPort, reservationDraftPort);
    }

    @Bean
    ActionHandler generalConsultationReservationHandler(
            HomeLocationPort homeLocationPort,
            ReservationDraftPort reservationDraftPort
    ) {
        return handler(ActionId.FIN_10_CONSULT_GENERAL, homeLocationPort, reservationDraftPort);
    }

    private static ActionHandler handler(
            ActionId actionId,
            HomeLocationPort homeLocationPort,
            ReservationDraftPort reservationDraftPort
    ) {
        return new ConsultationReservationActionHandler(
                actionId, homeLocationPort, reservationDraftPort);
    }
}
