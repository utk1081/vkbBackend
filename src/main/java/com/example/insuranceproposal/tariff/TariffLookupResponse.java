package com.example.insuranceproposal.tariff;

import java.math.BigDecimal;
import java.util.List;

public class TariffLookupResponse {

    private String currency;
    private List<Tariff> tariffs;
    private BigDecimal totalMonthlyPrice;

    public TariffLookupResponse() {
    }

    public TariffLookupResponse(String currency, List<Tariff> tariffs, BigDecimal totalMonthlyPrice) {
        this.currency = currency;
        this.tariffs = tariffs;
        this.totalMonthlyPrice = totalMonthlyPrice;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public List<Tariff> getTariffs() {
        return tariffs;
    }

    public void setTariffs(List<Tariff> tariffs) {
        this.tariffs = tariffs;
    }

    public BigDecimal getTotalMonthlyPrice() {
        return totalMonthlyPrice;
    }

    public void setTotalMonthlyPrice(BigDecimal totalMonthlyPrice) {
        this.totalMonthlyPrice = totalMonthlyPrice;
    }
}
