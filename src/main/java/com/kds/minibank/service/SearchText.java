package com.kds.minibank.service;

import java.text.Normalizer;
import java.util.Locale;

/** Bo dau va chu hoa cua tu khoa. Phai cho ket qua giong cot customer.full_name_search (migration V7). */
final class SearchText {

    private SearchText() {
    }

    static String normalize(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD)
                .replaceAll("[\\u0300-\\u036f]", "")
                // Chu D co gach khong tach duoc thanh D va dau
                .replace('\u0110', 'D')
                .replace('\u0111', 'd')
                .toLowerCase(Locale.ROOT);
    }
}
