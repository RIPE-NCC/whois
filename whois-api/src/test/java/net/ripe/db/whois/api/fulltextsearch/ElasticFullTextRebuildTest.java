package net.ripe.db.whois.api.fulltextsearch;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch.indices.DeleteIndexRequest;
import co.elastic.clients.elasticsearch.indices.ElasticsearchIndicesClient;
import co.elastic.clients.elasticsearch.indices.GetIndexRequest;
import co.elastic.clients.elasticsearch.indices.GetIndexResponse;
import co.elastic.clients.elasticsearch.indices.IndexState;
import net.ripe.db.whois.api.elasticsearch.ElasticIndexService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import javax.sql.DataSource;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class ElasticFullTextRebuildTest {

    @Mock private ElasticIndexService elasticIndexService;
    @Mock private ElasticsearchClient esClient;
    @Mock private ElasticsearchIndicesClient indicesClient;
    @Mock private GetIndexResponse getIndexResponse;
    @Mock private DataSource dataSource;

    private ElasticFullTextRebuild subject;

    @BeforeEach
    public void setUp() throws IOException {
        subject = new ElasticFullTextRebuild(elasticIndexService, List.of("localhost:9200"), dataSource, "TEST", "DEBUG");

        when(elasticIndexService.getClient()).thenReturn(esClient);
        when(esClient.indices()).thenReturn(indicesClient);
        when(indicesClient.get(any(GetIndexRequest.class))).thenReturn(getIndexResponse);
        lenient().when(indicesClient.get(any(Function.class))).thenCallRealMethod();
        lenient().when(indicesClient.delete(any(Function.class))).thenCallRealMethod();
    }

    @Test
    public void delete_old_indexes_does_not_delete_non_whois_index() throws IOException {
        final String currentIndex = "whois-20261201-120000";
        final String oldWhoisIndex = "whois-20261130-120000";

        when(getIndexResponse.indices()).thenReturn(Map.of(
                currentIndex, mock(IndexState.class),
                oldWhoisIndex, mock(IndexState.class),
                "metadata", mock(IndexState.class),
                "logsearch", mock(IndexState.class)
        ));

        ReflectionTestUtils.invokeMethod(subject, "deleteOldIndexes", currentIndex);

        // exactly one delete call, and only for the old whois index — never logsearch
        final ArgumentCaptor<DeleteIndexRequest> captor = ArgumentCaptor.forClass(DeleteIndexRequest.class);
        verify(indicesClient).delete(captor.capture());
        assertEquals(List.of(oldWhoisIndex), captor.getValue().index());
    }
}