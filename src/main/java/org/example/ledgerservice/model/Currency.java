package org.example.ledgerservice.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import lombok.Getter;

@Getter
public enum Currency {

    USD("US Dollar", 2),
    EUR("Euro", 2),
    GBP("British Pound", 2),
    JPY("Japanese Yen", 0),
    KRW("South Korean Won", 0),
    BHD("Bahraini Dinar", 3),
    KWD("Kuwaiti Dinar", 3),
    UZS("Uzbekistani Som", 2);

    private final String displayName;
    private final int exponent;
    private final long factor;

    Currency(String displayName, int exponent) {
        this.displayName = displayName;
        this.exponent = exponent;
        this.factor = (long) Math.pow(10, exponent);
    }

    public long toMinorUnits(BigDecimal majorAmount) {
        return majorAmount.movePointRight(exponent)
                .setScale(0, RoundingMode.UNNECESSARY)
                .longValueExact();
    }

    public BigDecimal toMajorUnits(long minorAmount) {
        return BigDecimal.valueOf(minorAmount, exponent);
    }
}
