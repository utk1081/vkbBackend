package com.example.insuranceproposal.tariff;

import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import jakarta.annotation.PostConstruct;

@Component
@Primary
public class RestTariffClient implements TariffClient {

    private final RestClient restClient;
    private final String baseUrl;

    public RestTariffClient(@Value("${tariff.service.base-url:http://localhost:8082}") String baseUrl) {
        this.baseUrl = baseUrl;
        this.restClient = RestClient.builder()
            .baseUrl(baseUrl)
            .build();
    }

    @PostConstruct
    public void init() {
        System.out.println("=== TariffClient initialized ===");
        System.out.println("Tariff service base URL: " + baseUrl);
    }

    @Override
    public Optional<Tariff> findById(String tariffId) {
        System.out.println("[TariffClient] Calling findById(" + tariffId + ")");
        try {
            Tariff tariff = restClient.get()
                .uri("/api/v1/tariffs/{tariffId}", tariffId)
                .retrieve()
                .onStatus(status -> status.is4xxClientError(), (request, response) -> {
                    throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Tariff not found: " + tariffId);
                })
                .body(Tariff.class);

            System.out.println("[TariffClient] findById(" + tariffId + ") result: " + tariff);
            return Optional.ofNullable(tariff);
        } catch (ResponseStatusException ex) {
            System.err.println("[TariffClient] findById(" + tariffId + ") returned HTTP error: " + ex.getMessage());
            throw ex;
        } catch (Exception ex) {
            System.err.println("[TariffClient] findById(" + tariffId + ") failed: " + ex.getMessage());
            ex.printStackTrace();
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Tariff service unavailable", ex);
        }
    }

    @Override
    @CircuitBreaker(name = "tariffService", fallbackMethod = "findAllFallback")
    public List<Tariff> findAll() {
        System.out.println("[TariffClient] Calling findAll()");
        try {
            Tariff[] tariffs = restClient.get()
                .uri("/api/v1/tariffs")
                .retrieve()
                .onStatus(status -> status.is4xxClientError(), (request, response) -> {
                    throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Tariff service unavailable");
                })
                .body(Tariff[].class);

            List<Tariff> result = tariffs == null ? List.of() : List.of(tariffs);
            System.out.println("[TariffClient] findAll() returned " + result.size() + " tariff(s)");
            return result;
        } catch (ResponseStatusException ex) {
            System.err.println("[TariffClient] findAll() HTTP error: " + ex.getMessage());
            throw ex;
        } catch (Exception ex) {
            System.err.println("[TariffClient] findAll() failed: " + ex.getMessage());
            ex.printStackTrace();
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Tariff service unavailable", ex);
        }
    }

    public List<Tariff> findAllFallback(Exception ex) {
        System.err.println("[TariffClient] findAll fallback triggered. Circuit is open or remote call failed: " + ex.getMessage());
        ex.printStackTrace();
        throw new ResponseStatusException(
            HttpStatus.SERVICE_UNAVAILABLE,
            "Tariff service unavailable. Circuit is open.",
            ex
        );
    }

    @Override
    @CircuitBreaker(name = "tariffService", fallbackMethod = "lookupTariffsFallback")
    public TariffLookupResponse lookupTariffs(List<String> tariffIds) {
        System.out.println("[TariffClient] Calling lookupTariffs(" + tariffIds + ")");
        try {
            TariffLookupResponse response = restClient.post()
                .uri("/api/v1/tariffs/lookup")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new TariffLookupRequest(tariffIds))
                .retrieve()
                .onStatus(status -> status.is4xxClientError(), (request, httpResponse) -> {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid tariff selection");
                })
                .body(TariffLookupResponse.class);

            System.out.println("[TariffClient] lookupTariffs(" + tariffIds + ") response: " + response);
            return response;
        } catch (ResponseStatusException ex) {
            System.err.println("[TariffClient] lookupTariffs(" + tariffIds + ") HTTP error: " + ex.getMessage());
            throw ex;
        } catch (Exception ex) {
            System.err.println("[TariffClient] lookupTariffs(" + tariffIds + ") failed: " + ex.getMessage());
            ex.printStackTrace();
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Tariff service unavailable", ex);
        }
    }

    public TariffLookupResponse lookupTariffsFallback(List<String> tariffIds, Exception ex) {
        System.err.println("[TariffClient] lookupTariffs fallback triggered. Circuit is open or remote call failed: " + ex.getMessage());
        ex.printStackTrace();
        throw new ResponseStatusException(
            HttpStatus.SERVICE_UNAVAILABLE,
            "Tariff service unavailable. Circuit is open.",
            ex
        );
    }

    private static class TariffLookupRequest {
        private final List<String> tariffIds;

        private TariffLookupRequest(List<String> tariffIds) {
            this.tariffIds = tariffIds;
        }

        public List<String> getTariffIds() {
            return tariffIds;
        }
    }
}