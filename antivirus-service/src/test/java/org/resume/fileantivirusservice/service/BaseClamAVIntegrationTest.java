package org.resume.fileantivirusservice.service;

import org.junit.jupiter.api.BeforeEach;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;
import xyz.capybara.clamav.ClamavClient;

import java.time.Duration;

@Testcontainers
abstract class BaseClamAVIntegrationTest {

    private static final String CLAMAV_IMAGE = "clamav/clamav:1.5.2";
    private static final int CLAMAV_PORT = 3310;
    private static final Duration STARTUP_TIMEOUT = Duration.ofMinutes(5);

    @Container
    private static final GenericContainer<?> CLAMAV = new GenericContainer<>(DockerImageName.parse(CLAMAV_IMAGE))
            .withExposedPorts(CLAMAV_PORT)
            .waitingFor(Wait.forSuccessfulCommand("clamdscan --ping 1").withStartupTimeout(STARTUP_TIMEOUT));

    protected ClamAVService clamAVService;

    @BeforeEach
    void setUpClamAVService() {
        clamAVService = new ClamAVService(new ClamavClient(CLAMAV.getHost(), CLAMAV.getMappedPort(CLAMAV_PORT)));
    }
}
