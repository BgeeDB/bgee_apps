package org.bgee.model.dao.mysql.expressiondata.rawdata.rnaseq;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.Collection;
import java.util.List;
import java.util.Properties;
import java.util.Set;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.bgee.model.dao.api.expressiondata.rawdata.DAORawDataFilter;
import org.bgee.model.dao.api.expressiondata.rawdata.rnaseq.RNASeqLibraryAnnotatedSampleDAO;
import org.bgee.model.dao.mysql.TestAncestor;
import org.bgee.model.dao.mysql.connector.MySQLDAOManager;
import org.bgee.model.dao.mysql.connector.mock.MockDriver;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

/**
 * Unit tests for {@link MySQLRNASeqResultAnnotatedSampleDAO}, checking the SQL queries
 * sent to the database.
 */
public class MySQLRNASeqResultAnnotatedSampleDAOTest extends TestAncestor {

    private final static Logger log =
            LogManager.getLogger(MySQLRNASeqResultAnnotatedSampleDAOTest.class.getName());

    private final static String HINT = "/*+ SET_VAR(range_optimizer_max_mem_size=67108864) */";

    private MySQLDAOManager manager;

    @Override
    protected Logger getLogger() {
        return log;
    }

    @Before
    public void initManager() {
        MockDriver.initialize();
        Properties props = new Properties();
        props.setProperty(MySQLDAOManager.JDBC_URL_KEY, MockDriver.MOCKURL);
        props.setProperty(MySQLDAOManager.JDBC_DRIVER_NAMES_KEY, MockDriver.class.getName());
        this.manager = new MySQLDAOManager();
        this.manager.setParameters(props);
    }

    @After
    public void closeConnection() throws SQLException {
        this.manager.getConnection().close();
        MockDriver.initialize();
    }

    /**
     * The hint must directly follow the SELECT keyword, otherwise MySQL ignores it.
     */
    @Test
    public void shouldUseHintInResultQuery() throws SQLException {
        List<String> queries = this.getQueries(null);
        assertEquals("Incorrect number of queries", 2, queries.size());
        assertFalse("The query retrieving the sample IDs should have no hint: " + queries.get(0),
                queries.get(0).contains("/*+"));
        String resultQuery = queries.get(1);
        assertTrue("Incorrect start of query: " + resultQuery,
                resultQuery.startsWith("SELECT " + HINT + " DISTINCT "
                        + MySQLRNASeqResultAnnotatedSampleDAO.TABLE_NAME + ".* "));
        assertTrue("Incorrect filter on sample IDs: " + resultQuery,
                resultQuery.contains("rnaSeqLibraryAnnotatedSampleId IN (?, ?)")
                || resultQuery.contains("rnaSeqLibraryAnnotatedSampleId IN (?,?)"));
    }

    /**
     * Same test when the query also uses STRAIGHT_JOIN, because of a filter on genes.
     */
    @Test
    public void shouldUseHintInResultQueryWithGenes() throws SQLException {
        List<String> queries = this.getQueries(
                Set.of(new DAORawDataFilter(Set.of(10), null, null)));
        assertEquals("Incorrect number of queries", 2, queries.size());
        String resultQuery = queries.get(1);
        assertTrue("Incorrect start of query: " + resultQuery,
                resultQuery.startsWith("SELECT " + HINT + " DISTINCT STRAIGHT_JOIN "
                        + MySQLRNASeqResultAnnotatedSampleDAO.TABLE_NAME + ".* "));
        assertTrue("Incorrect filter on genes: " + resultQuery,
                resultQuery.contains("bgeeGeneId IN (?)"));
    }

    /**
     * @param filters   A {@code Collection} of {@code DAORawDataFilter}s used to retrieve
     *                  single-cell results. Two samples always match them.
     * @return          A {@code List} of {@code String}s that are the SQL queries prepared, in order.
     */
    private List<String> getQueries(Collection<DAORawDataFilter> filters) throws SQLException {
        ResultSetMetaData metaData = mock(ResultSetMetaData.class);
        when(metaData.getColumnCount()).thenReturn(1);
        when(metaData.getColumnLabel(1)).thenReturn(
                RNASeqLibraryAnnotatedSampleDAO.Attribute.ID.getTOFieldName());
        ResultSet sampleIds = mock(ResultSet.class);
        when(sampleIds.getMetaData()).thenReturn(metaData);
        when(sampleIds.next()).thenReturn(true, true, false);
        when(sampleIds.getInt(1)).thenReturn(1, 2);
        when(MockDriver.getMockStatement().executeQuery()).thenReturn(sampleIds);

        new MySQLRNASeqResultAnnotatedSampleDAO(this.manager).getResultAnnotatedSamples(
                filters, true, 0L, 50, null, null);

        ArgumentCaptor<String> queries = ArgumentCaptor.forClass(String.class);
        verify(MockDriver.getMockConnection(), times(2)).prepareStatement(queries.capture());
        return queries.getAllValues();
    }
}
