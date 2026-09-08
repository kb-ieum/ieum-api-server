package com.kbieum.backend;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class DemoLocationSeedTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void 박정순_거주지와_병원_장소가_발표_시나리오_좌표로_시드된다() {
        Map<String, Object> home = address("ad_demo_home");
        Map<String, Object> hospital = address("ad_demo_hospital");
        Map<String, Object> branch = jdbcTemplate.queryForMap("""
                SELECT p.lat, p.lng
                FROM organization o
                JOIN place p ON p.place_id = o.place_id
                WHERE o.org_id = 'org_1'
                """);

        assertThat(home.get("address_text")).isEqualTo("경상북도 울진군 매화면 기양1리");
        assertThat(hospital.get("address_text"))
                .isEqualTo("경상북도 울진군 울진읍 울진중앙로 136, 울진농협 3층");
        assertThat(jdbcTemplate.queryForObject("""
                SELECT home_address_id
                FROM "user"
                WHERE phone_number = '01011110001'
                """, String.class)).isEqualTo("ad_demo_home");
        assertThat(distanceM(home, hospital)).isBetween(10_000.0, 10_300.0);
        assertThat(distanceM(hospital, branch)).isLessThan(1_500.0);
    }

    private Map<String, Object> address(String addressId) {
        return jdbcTemplate.queryForMap("""
                SELECT address_text, lat, lng
                FROM address
                WHERE address_id = ?
                """, addressId);
    }

    private static double distanceM(Map<String, Object> from, Map<String, Object> to) {
        double lat1 = ((Number) from.get("lat")).doubleValue();
        double lng1 = ((Number) from.get("lng")).doubleValue();
        double lat2 = ((Number) to.get("lat")).doubleValue();
        double lng2 = ((Number) to.get("lng")).doubleValue();
        double latDistance = Math.toRadians(lat2 - lat1);
        double lngDistance = Math.toRadians(lng2 - lng1);
        double a = Math.sin(latDistance / 2) * Math.sin(latDistance / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(lngDistance / 2) * Math.sin(lngDistance / 2);
        return 6_371_000 * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }
}
