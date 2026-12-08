package com.example.cdcsample.client;

import com.example.cdcsample.dto.ProductSnapshot;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

/** Gọi REST sang Data Emulator. */
@Component
public class EmulatorClient {

	private final RestClient restClient;

	public EmulatorClient(RestClient.Builder builder, @Value("${cdc.emulator.base-url}") String baseUrl) {
		this.restClient = builder.baseUrl(baseUrl).build();
	}

	public List<ProductSnapshot> listProducts() {
		List<ProductSnapshot> products = restClient.get()
				.uri("/products")
				.retrieve()
				.body(new ParameterizedTypeReference<List<ProductSnapshot>>() {
				});
		return Objects.requireNonNullElse(products, List.of());
	}

	/** Trả về empty khi emulator báo 404 (product đã bị xoá). */
	public Optional<ProductSnapshot> getProduct(long productId) {
		try {
			return Optional.ofNullable(restClient.get()
					.uri("/products/{id}", productId)
					.retrieve()
					.body(ProductSnapshot.class));
		} catch (HttpClientErrorException.NotFound ex) {
			return Optional.empty();
		}
	}
}
