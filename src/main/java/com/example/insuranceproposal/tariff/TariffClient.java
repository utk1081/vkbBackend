package com.example.insuranceproposal.tariff;

import java.util.List;
import java.util.Optional;

public interface TariffClient {

	 Optional<Tariff> findById(String tariffId);

	    List<Tariff> findAll();
	    
	    default TariffLookupResponse lookupTariffs(List<String> tariffIds) {
	        List<Tariff> tariffs = findByIds(tariffIds);
	        return new TariffLookupResponse(
	            "EUR",
	            tariffs,
	            tariffs.stream()
	                .map(Tariff::getMonthlyPrice)
	                .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add)
	        );
	    }

	    default List<Tariff> findByIds(List<String> tariffIds) {
	         if (tariffIds == null || tariffIds.isEmpty()) {
	             return List.of();
	         }

	         return tariffIds.stream()
	             .map(this::findById)
	             .flatMap(Optional::stream)
	             .toList();
	     }
}