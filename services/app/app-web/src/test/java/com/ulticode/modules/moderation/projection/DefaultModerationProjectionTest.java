package com.ulticode.modules.moderation.projection;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ulticode.app.user.port.DefaultUserFactsReadProjection;
import com.ulticode.app.user.port.UserProfileReadMapper;
import com.ulticode.auth.api.dto.AuthAccountDTO;
import com.ulticode.auth.api.service.AccountQueryService;
import com.ulticode.common.exception.BusinessException;
import com.ulticode.common.rpc.RpcResult;
import com.ulticode.modules.moderation.dto.AppealVO;
import com.ulticode.modules.moderation.dto.QueryAppealsDTO;
import com.ulticode.modules.moderation.dto.QueryReportsDTO;
import com.ulticode.modules.moderation.dto.ReportVO;
import com.ulticode.modules.moderation.entity.Appeal;
import com.ulticode.modules.moderation.entity.Report;
import com.ulticode.modules.moderation.mapper.AppealMapper;
import com.ulticode.modules.moderation.mapper.ReportMapper;
import com.ulticode.modules.moderation.port.adapter.ModerationUserReadAdapter;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class DefaultModerationProjectionTest {

    private final ReportMapper reports = mock(ReportMapper.class);
    private final AppealMapper appeals = mock(AppealMapper.class);
    private final AccountQueryService auth = mock(AccountQueryService.class);
    private final DefaultModerationProjection projection;

    DefaultModerationProjectionTest() {
        var facts = new DefaultUserFactsReadProjection(mock(UserProfileReadMapper.class));
        facts.setAccountQueryService(auth);
        projection = new DefaultModerationProjection(null, reports, appeals,
                new ModerationUserReadAdapter(facts), null);
    }

    @Test
    void reportPageKeepsRawIdsAndOrderButLooksUpCanonicalIdsOnce() {
        var rows = List.of(report(" u1 "), report("missing"), report("u1"), report(null), report("  "));
        when(reports.selectPage(any(), any())).thenReturn(new Page<Report>(1, 20, 42).setRecords(rows));
        var ids = Set.of("u1", "missing");
        when(auth.getAccountsByIds(ids)).thenReturn(RpcResult.success(
                List.of(account("unrequested"), account("u1")), "trace"));

        var page = projection.listReports(new QueryReportsDTO());

        assertThat(page.getTotal()).isEqualTo(42);
        assertThat(page.getItems()).extracting(ReportVO::getReporterId).containsExactly(" u1 ", "missing", "u1", null, "  ");
        assertThat(page.getItems()).extracting(ReportVO::getReporterUsername).containsExactly("name-u1", null, "name-u1", null, null);
        assertThat(page.getItems().get(0).getReporterName()).isEqualTo("name-u1");
        verify(auth).getAccountsByIds(ids);
        verifyNoMoreInteractions(auth);
    }

    @Test
    void appealPageSharesOneBatchAcrossRolesAndMatchesById() {
        var rows = List.of(appeal("me", " mod "), appeal("mod", "me"), appeal("me", null));
        when(appeals.selectPage(any(), any())).thenReturn(new Page<Appeal>(1, 20, 3).setRecords(rows));
        var ids = Set.of("me", "mod");
        when(auth.getAccountsByIds(ids)).thenReturn(RpcResult.success(List.of(account("mod"), account("me")), "trace"));

        var items = projection.listAppeals(new QueryAppealsDTO()).getItems();

        assertThat(items).extracting(AppealVO::getAppellantUsername).containsExactly("name-me", "name-mod", "name-me");
        assertThat(items).extracting(AppealVO::getReviewedByName).containsExactly("name-mod", "name-me", null);
        assertThat(items.get(0).getAppellantName()).isEqualTo("name-me");
        assertThat(items.get(0).getReviewedById()).isEqualTo(" mod ");
        verify(auth).getAccountsByIds(ids);
        verifyNoMoreInteractions(auth);
    }

    @Test
    void entityReportsSkipEmptyAndBlankOnlyLookupsAndBatchRepeatedReporters() {
        when(reports.findByEntity("post", "p")).thenReturn(List.of())
                .thenReturn(List.of(report(null), report("\t")))
                .thenReturn(List.of(report("u"), report("u")));
        assertThat(projection.reportsForEntity("post", "p")).isEmpty();
        assertThat(projection.reportsForEntity("post", "p")).extracting(ReportVO::getReporterName).containsOnlyNulls();
        verifyNoInteractions(auth);

        when(auth.getAccountsByIds(Set.of("u"))).thenReturn(RpcResult.success(List.of(account("u")), "trace"));
        assertThat(projection.reportsForEntity("post", "p")).extracting(ReportVO::getReporterName)
                .containsExactly("name-u", "name-u");
        verify(auth).getAccountsByIds(Set.of("u"));
        verifyNoMoreInteractions(auth);
    }

    @Test
    void detailAndWriteProjectionsStillReadOneUserAtATime() {
        when(reports.selectById("r")).thenReturn(report("me"));
        when(auth.getAccountById("me")).thenReturn(RpcResult.success(account("me"), "trace"));

        assertThat(projection.reportById("r").getReporterUsername()).isEqualTo("name-me");
        assertThat(projection.toAppealVO(appeal("me", null)).getAppellantName()).isEqualTo("name-me");
        verify(auth, times(2)).getAccountById("me");
        verifyNoMoreInteractions(auth);
    }

    @Test
    void myAppealsFailsClosedOnSecondBatchAndRecoversWithoutCachedResults() {
        var rows = IntStream.range(0, 100).mapToObj(i -> appeal("me", "mod" + i)).toList();
        when(appeals.selectList(any())).thenReturn(rows);
        var first = RpcResult.success(List.of(account("me")), "trace");
        when(auth.getAccountsByIds(any())).thenReturn(first).thenThrow(new IllegalStateException("offline"))
                .thenReturn(first).thenReturn(RpcResult.success(List.of(account("mod99")), "trace"));

        assertThatThrownBy(() -> projection.myAppeals("me")).isInstanceOf(BusinessException.class)
                .hasMessageContaining("Auth account query unavailable");

        var items = projection.myAppeals("me");
        assertThat(items).hasSize(100);
        assertThat(items.get(0).getAppellantName()).isEqualTo("name-me");
        assertThat(items.get(0).getReviewedByName()).isNull();
        assertThat(items.get(items.size() - 1).getReviewedByName()).isEqualTo("name-mod99");
        verify(auth, times(2)).getAccountsByIds(Set.of("mod99"));
        verify(auth, times(2)).getAccountsByIds(argThat(ids -> ids.size() == 100));
        verifyNoMoreInteractions(auth);
    }

    private static Report report(String reporter) {
        var row = new Report();
        row.setReporterId(reporter);
        return row;
    }

    private static Appeal appeal(String appellant, String reviewer) {
        var row = new Appeal();
        row.setAppellantId(appellant);
        row.setReviewedById(reviewer);
        return row;
    }

    private static AuthAccountDTO account(String id) {
        return new AuthAccountDTO(id, "name-" + id, null, "USER", true, false, null, null, null, null, 0L);
    }
}
