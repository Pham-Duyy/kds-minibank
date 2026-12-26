package com.kds.minibank.service;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Che ten nguoi nhan (UC-22, UC-23): "Nguyễn Văn An" thanh "N. V. An". So tai khoan tang dan nen de doan;
 * tra ten day du thi ai co tai khoan cung lay duoc danh sach khach hang.
 */
final class NameMasker {

    private NameMasker() {
    }

    static String mask(String fullName) {
        // NFC de chu cai va dau nam chung mot ky tu, khong bi cat mat dau
        String[] words = Normalizer.normalize(fullName, Normalizer.Form.NFC).strip().split("\\s+");
        StringBuilder masked = new StringBuilder();
        for (int i = 0; i < words.length - 1; i++) {
            masked.append(Character.toString(words[i].codePointAt(0)).toUpperCase(Locale.ROOT)).append(". ");
        }
        return masked.append(words[words.length - 1]).toString();
    }
}
