package ua.garage.lelviv.outages.exception;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import ua.garage.lelviv.common.exception.ExceptionProperties;
import ua.garage.lelviv.common.exception.ProblemDetailFactory;

class LoeOutagesExceptionHandlerTest {

    private final LoeOutagesExceptionHandler handler = new LoeOutagesExceptionHandler(
            new ProblemDetailFactory(new ExceptionProperties("https://lelviv.pp.ua/errors")));

    @Test
    void handleFetchExceptionReturnsBadGatewayProblemDetail() {
        ProblemDetail detail = handler.handleFetchException(new LoeOutagesFetchException("LOE down"));

        assertThat(detail.getStatus()).isEqualTo(HttpStatus.BAD_GATEWAY.value());
        assertThat(detail.getTitle()).isEqualTo("LOE Outages Fetch Failed");
        assertThat(detail.getDetail()).isEqualTo("LOE down");
    }

    @Test
    void handleParseExceptionReturnsBadGatewayProblemDetail() {
        ProblemDetail detail = handler.handleParseException(new LoeOutagesParseException("Bad HTML"));

        assertThat(detail.getStatus()).isEqualTo(HttpStatus.BAD_GATEWAY.value());
        assertThat(detail.getTitle()).isEqualTo("LOE Outages Parse Failed");
        assertThat(detail.getDetail()).isEqualTo("Bad HTML");
    }
}
