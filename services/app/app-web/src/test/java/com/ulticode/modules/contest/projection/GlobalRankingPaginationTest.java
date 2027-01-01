package com.ulticode.modules.contest.projection;

import com.ulticode.modules.contest.entity.GlobalRanking;
import com.ulticode.modules.contest.mapper.GlobalRankingMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GlobalRankingPaginationTest {

    @Mock GlobalRankingMapper mapper;
    @InjectMocks DefaultContestProjection projection;

    @Test
    void countryPageKeepsGlobalRankAndProfileWithFilteredTotal() {
        GlobalRanking ranking = new GlobalRanking();
        ranking.setGlobalRank(8982);
        ranking.setUserId("u1");
        ranking.setUsername("player");
        ranking.setName("Player One");
        ranking.setAvatar("app/avatars/u1/photo.png");
        ranking.setRating(1700);
        ranking.setCountry("CN");
        when(mapper.countByCountry("CN")).thenReturn(4491L);
        when(mapper.findByCountryPaginated("CN", 10, 4490L)).thenReturn(List.of(ranking));

        var result = projection.getGlobalRankingsPaginated(450, 10, "CN");

        assertThat(result.getTotal()).isEqualTo(4491L);
        assertThat(result.getTotalPages()).isEqualTo(450);
        assertThat(result.getPage()).isEqualTo(450);
        assertThat(result.getItems()).singleElement().satisfies(item -> {
            assertThat(item.getRank()).isEqualTo(8982);
            assertThat(item.getUserId()).isEqualTo("u1");
            assertThat(item.getUsername()).isEqualTo("player");
            assertThat(item.getName()).isEqualTo("Player One");
            assertThat(item.getAvatar()).isEqualTo("/api/users/avatars/u1/photo.png");
            assertThat(item.getScore()).isEqualTo(1700L);
            assertThat(item.getCountry()).isEqualTo("CN");
        });
        verify(mapper).countByCountry("CN");
        verify(mapper).findByCountryPaginated("CN", 10, 4490L);
        verifyNoMoreInteractions(mapper);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "  ")
    void blankCountryUsesUnfilteredDefaults(String country) {
        when(mapper.countTotal()).thenReturn(51L);
        var page = projection.getGlobalRankingsPaginated(-1, 0, country);
        assertThat(page.getPage()).isOne();
        assertThat(page.getPageSize()).isEqualTo(50);
        assertThat(page.getTotal()).isEqualTo(51L);
        verify(mapper).findRankingsPaginated(50, 0L);
    }

    @ParameterizedTest
    @CsvSource({
            "XX, 1, 10, 0, 10",
            "CN, 501, 10, 5000, 10",
            "CN, 2147483647, 101, 5000, 100"
    })
    void emptyAndPastEndPagesOnlyCountAndNeverWrapOffsets(
            String country, int page, int limit, long total, int expectedLimit) {
        when(mapper.countByCountry(country)).thenReturn(total);

        var result = projection.getGlobalRankingsPaginated(page, limit, country);

        assertThat(result.getItems()).isEmpty();
        assertThat(result.getTotal()).isEqualTo(total);
        assertThat(result.getPage()).isEqualTo(page);
        assertThat(result.getPageSize()).isEqualTo(expectedLimit);
        verify(mapper).countByCountry(country);
        verifyNoMoreInteractions(mapper);
    }
}
