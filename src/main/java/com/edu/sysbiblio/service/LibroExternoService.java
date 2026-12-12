package com.edu.sysbiblio.service;

import com.edu.sysbiblio.dto.response.LibroExternoResponse;
import com.edu.sysbiblio.dto.response.LibroExternoResumenResponse;
import com.edu.sysbiblio.exception.ExternalServiceException;
import com.edu.sysbiblio.exception.ExternalTimeoutException;
import com.edu.sysbiblio.exception.ResourceNotFoundException;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.net.SocketTimeoutException;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeoutException;

@Service
public class LibroExternoService {

    private final RestTemplate restTemplate;
    private final WebClient webClient;
    private final String openLibraryBaseUrl;
    private final long readTimeoutMs;

    public LibroExternoService(RestTemplate restTemplate, WebClient webClient,
                               @Value("${app.external.openlibrary.base-url}") String openLibraryBaseUrl,
                               @Value("${app.external.read-timeout-ms}") long readTimeoutMs) {
        this.restTemplate = restTemplate;
        this.webClient = webClient;
        this.openLibraryBaseUrl = openLibraryBaseUrl.replaceAll("/+$", "");
        this.readTimeoutMs = readTimeoutMs;
    }

    public LibroExternoResponse buscarPorIsbn(String isbn) {
        OpenLibraryBook payload;
        try {
            payload = restTemplate.getForObject(openLibraryBaseUrl + "/isbn/" + isbn + ".json", OpenLibraryBook.class);
        } catch (HttpStatusCodeException ex) {
            if (ex.getStatusCode() == HttpStatus.NOT_FOUND) {
                throw new ResourceNotFoundException("Libro externo no encontrado para ISBN " + isbn);
            }
            throw new ExternalServiceException("Open Library respondió " + ex.getStatusCode().value(), ex);
        } catch (ResourceAccessException ex) {
            if (esTimeout(ex)) {
                throw new ExternalTimeoutException("Tiempo de espera agotado consultando Open Library", ex);
            }
            throw new ExternalServiceException("No se pudo contactar Open Library", ex);
        } catch (RestClientException ex) {
            throw new ExternalServiceException("Error consultando Open Library", ex);
        }
        if (payload == null) {
            throw new ResourceNotFoundException("Libro externo no encontrado para ISBN " + isbn);
        }
        String isbnRespuesta = payload.isbn13() != null && !payload.isbn13().isEmpty()
                ? payload.isbn13().get(0) : isbn;
        return new LibroExternoResponse(
                isbnRespuesta,
                payload.title(),
                payload.publishDate(),
                payload.numberOfPages(),
                payload.publishers() == null ? List.of() : payload.publishers());
    }

    public List<LibroExternoResumenResponse> buscar(String q) {
        GoogleBooksResponse payload;
        try {
            // shortcut: el endpoint es WebMVC y no puede devolver Mono sin stack reactivo; se mantiene el pipeline Mono de WebClient (diseño async de la spec) y block() solo en este borde MVC, upgrade: controller WebFlux si se necesita async real
            payload = webClient.get()
                    .uri(uriBuilder -> uriBuilder.path("/volumes").queryParam("q", q).build())
                    .retrieve()
                    .bodyToMono(GoogleBooksResponse.class)
                    .timeout(Duration.ofMillis(readTimeoutMs))
                    .block();
        } catch (WebClientResponseException ex) {
            throw new ExternalServiceException("Google Books respondió " + ex.getStatusCode().value(), ex);
        } catch (Exception ex) {
            if (esTimeout(ex)) {
                throw new ExternalTimeoutException("Tiempo de espera agotado consultando Google Books", ex);
            }
            throw new ExternalServiceException("No se pudo contactar Google Books", ex);
        }
        if (payload == null || payload.items() == null) {
            return List.of();
        }
        return payload.items().stream()
                .map(item -> {
                    VolumeInfo info = item.volumeInfo();
                    return new LibroExternoResumenResponse(
                            item.id(),
                            info == null ? null : info.title(),
                            info == null || info.authors() == null ? List.of() : info.authors(),
                            info == null ? null : info.publisher(),
                            info == null ? null : info.publishedDate(),
                            info == null ? null : info.description());
                })
                .toList();
    }

    private boolean esTimeout(Throwable ex) {
        for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
            if (cause instanceof SocketTimeoutException || cause instanceof TimeoutException) {
                return true;
            }
        }
        return false;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record OpenLibraryBook(
            @JsonProperty("isbn_13") List<String> isbn13,
            String title,
            @JsonProperty("publish_date") String publishDate,
            @JsonProperty("number_of_pages") Integer numberOfPages,
            List<String> publishers) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record GoogleBooksResponse(List<GoogleItem> items) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record GoogleItem(String id, VolumeInfo volumeInfo) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record VolumeInfo(String title, List<String> authors, String publisher,
                              String publishedDate, String description) {
    }
}
