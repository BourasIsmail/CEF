package ma.entraidenationale.cef.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import ma.entraidenationale.cef.common.BusinessRuleException;

class PasswordPolicyTest {

    private static String codeOf(String password, String email, String... names) {
        return ((BusinessRuleException) org.junit.jupiter.api.Assertions.assertThrows(BusinessRuleException.class,
                () -> PasswordPolicy.check(password, email, names))).getCode();
    }

    @Test
    void acceptsAStrongPassword() {
        assertThatCode(() -> PasswordPolicy.check("Rk4%Tn8&Qp2#Zw", "taza@cef.ma", "Taza", "تازة")).doesNotThrowAnyException();
    }

    @Test
    void refusesWeakCompositionOrLength() {
        for (String p : new String[] {"Aa1!", "alllowercase1!x", "ALLUPPERCASE1!X", "NoDigitsHere!!ab", "NoSpecial1234Abc", "A1!" + "b".repeat(80)}) {
            assertThat(codeOf(p, null)).as(p).isEqualTo("password.weak");
        }
    }

    @Test
    void refusesPredictablePasswordsIgnoringAccentsCaseAndSubstitutions() {
        assertThat(codeOf("Éntraide-Zq7#Kd2$", null)).isEqualTo("password.common");
        assertThat(codeOf("P@55w0rd-Zq7#Kd2$X", null)).isEqualTo("password.common"); // password
        assertThat(codeOf("Zq7#Kd2$-AAAA-bz", null)).isEqualTo("password.common");
        assertThat(codeOf("Zq7#Kd2$-9876-bz", null)).isEqualTo("password.common");
        assertThat(codeOf("Zq7#Kd2$-abcd-Bz", null)).isEqualTo("password.common");
        assertThat(codeOf("Taza-Zq7#Kd2$-Lm9!", "taza@entraide.ma")).isEqualTo("password.common");
        assertThat(codeOf("Zq7#Kd2$-Béni-Mellal!", null, "Béni Mellal")).isEqualTo("password.common");
        assertThat(codeOf("Zq7#Kd2$-تازة-Lm9!", null, "Taza", "تازة")).isEqualTo("password.common");
    }

    @Test
    void shortPartsOfTheEmailAreIgnored() {
        assertThatCode(() -> PasswordPolicy.check("Zq7#ma-Kd2$-Lm9!x", "ab@ma.ma")).doesNotThrowAnyException();
    }

    @Test
    void refusesMoreThan72Bytes() {
        assertThatThrownBy(() -> PasswordPolicy.check("Zq7#Kd2$Lm9!Bw".repeat(6))).isInstanceOf(BusinessRuleException.class);
    }
}
