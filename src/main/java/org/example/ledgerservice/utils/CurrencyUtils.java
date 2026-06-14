package org.example.ledgerservice.utils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import org.example.ledgerservice.model.Currency;

public final class CurrencyUtils {

    private CurrencyUtils() {}

    // Approximate mid-market rates: 1 unit of currency = X USD
    private static final Map<Currency, BigDecimal> USD_RATES = Map.of(
            Currency.USD, new BigDecimal("1.0000"),
            Currency.EUR, new BigDecimal("1.0800"),
            Currency.GBP, new BigDecimal("1.2700"),
            Currency.JPY, new BigDecimal("0.006700"),
            Currency.KRW, new BigDecimal("0.000720"),
            Currency.BHD, new BigDecimal("2.6500"),
            Currency.KWD, new BigDecimal("3.2400"),
            Currency.UZS, new BigDecimal("0.00007900")
    );

    public static long convert(long amount, Currency from, Currency to) {
        if (from == to) return amount;
        BigDecimal fromRate = USD_RATES.get(from);
        BigDecimal toRate = USD_RATES.get(to);
        return from.toMajorUnits(amount)
                .multiply(fromRate)
                .divide(toRate, to.getExponent() + 4, RoundingMode.HALF_UP)
                .movePointRight(to.getExponent())
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact();
    }

}
