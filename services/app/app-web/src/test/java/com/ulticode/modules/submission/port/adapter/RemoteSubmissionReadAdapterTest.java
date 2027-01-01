package com.ulticode.modules.submission.port.adapter;

import com.ulticode.submission.api.dto.SubmissionVO;
import com.ulticode.submission.api.service.SubmissionReadPort;
import org.apache.dubbo.rpc.RpcException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RemoteSubmissionReadAdapterTest {

    @Mock private SubmissionReadPort remote;
    @InjectMocks private RemoteSubmissionReadAdapter adapter;

    @Test
    void skipsRemoteReadForEmptyOrNullIds() {
        assertThat(adapter.toVOs(List.of())).isEmpty();
        assertThat(adapter.toVOs(null)).isEmpty();

        verifyNoInteractions(remote);
    }

    @Test
    void delegatesNonEmptyIdsAndPropagatesRemoteFailures() {
        List<String> ids = List.of("sub-2", "sub-1");
        List<SubmissionVO> rows = List.of(new SubmissionVO(), new SubmissionVO());
        RpcException offline = new RpcException("offline");
        when(remote.toVOs(ids)).thenReturn(rows).thenThrow(offline);

        assertThat(adapter.toVOs(ids)).isSameAs(rows);
        assertThatThrownBy(() -> adapter.toVOs(ids)).isSameAs(offline);
    }
}
