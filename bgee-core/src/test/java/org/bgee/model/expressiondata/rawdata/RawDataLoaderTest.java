package org.bgee.model.expressiondata.rawdata;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.bgee.model.TestAncestor;
import org.bgee.model.dao.api.exception.DAOException;
import org.bgee.model.dao.api.expressiondata.DAODataType;
import org.bgee.model.dao.api.expressiondata.rawdata.DAORawDataFilter;
import org.bgee.model.dao.api.expressiondata.rawdata.RawDataCountDAO;
import org.bgee.model.dao.api.expressiondata.rawdata.RawDataCountDAO.RawDataCountContainerTO;
import org.bgee.model.expressiondata.baseelements.DataType;
import org.bgee.model.expressiondata.rawdata.RawDataLoader.InformationType;
import org.bgee.model.expressiondata.rawdata.RawDataProcessedFilter.RawDataProcessedFilterConditionPart;
import org.bgee.model.expressiondata.rawdata.RawDataProcessedFilter.RawDataProcessedFilterGeneSpeciesPart;
import org.bgee.model.expressiondata.rawdata.RawDataProcessedFilter.RawDataProcessedFilterInvariablePart;
import org.bgee.model.expressiondata.rawdata.baseelements.RawDataDataType;
import org.bgee.model.expressiondata.rawdata.insitu.InSituCountContainer;
import org.bgee.model.expressiondata.rawdata.rnaseq.RnaSeqCountContainer;
import org.junit.Before;
import org.junit.Test;

/**
 * Test the counts returned by {@link RawDataLoader}.
 *
 * @version Bgee 16.0, Nov. 2026
 * @since Bgee 16.0, Nov. 2026
 */
public class RawDataLoaderTest extends TestAncestor {
    private final static Logger log = LogManager.getLogger(RawDataLoaderTest.class.getName());

    private final static EnumSet<InformationType> ALL_INFO_TYPES = EnumSet.allOf(InformationType.class);
    private final static int SPECIES_ID = 9606;

    private RawDataCountDAO rawDataCountDAO;

    @Override
    protected Logger getLogger() {
        return log;
    }

    @Before
    public void mockRawDataCountDAO() {
        this.rawDataCountDAO = mock(RawDataCountDAO.class);
        when(this.manager.getRawDataCountDAO()).thenReturn(this.rawDataCountDAO);
    }

    private RawDataLoader createLoader(Set<DAORawDataFilter> daoFilters) {
        return new RawDataLoader(this.serviceFactory, new RawDataProcessedFilter(null, daoFilters,
                new RawDataProcessedFilterGeneSpeciesPart(Set.of(), Map.of(), SPECIES),
                new RawDataProcessedFilterConditionPart(Set.of(), Map.of()),
                new RawDataProcessedFilterInvariablePart(GENE_BIO_TYPES, SOURCES)));
    }

    /**
     * Each data type has different counts, to check that the counts of bulk RNA-Seq
     * and single-cell RNA-Seq data are not mixed up.
     */
    private void mockStoredCounts(Integer speciesId) {
        when(this.rawDataCountDAO.getStoredCount(DAODataType.IN_SITU, speciesId))
        .thenReturn(new RawDataCountContainerTO(1, null, 3L, null, 2));
        when(this.rawDataCountDAO.getStoredCount(DAODataType.RNA_SEQ, speciesId))
        .thenReturn(new RawDataCountContainerTO(11, 13, 14L, 12, null));
        //More than the max value of an Integer
        when(this.rawDataCountDAO.getStoredCount(DAODataType.SC_RNA_SEQ, speciesId))
        .thenReturn(new RawDataCountContainerTO(21, 23, 5000000000L, 22, null));
    }

    private void checkStoredCountsUsed(RawDataLoader loader, Integer speciesId) {
        assertEquals(new InSituCountContainer(1, 2, 3L),
                loader.loadDataCount(ALL_INFO_TYPES, RawDataDataType.getRawDataDataType(DataType.IN_SITU)));
        assertEquals(new RnaSeqCountContainer(11, 12, 13, 14L),
                loader.loadDataCount(ALL_INFO_TYPES, RawDataDataType.getRawDataDataType(DataType.RNA_SEQ)));
        assertEquals(new RnaSeqCountContainer(21, 22, 23, 5000000000L),
                loader.loadDataCount(ALL_INFO_TYPES, RawDataDataType.getRawDataDataType(DataType.SC_RNA_SEQ)));

        verify(this.rawDataCountDAO).getStoredCount(DAODataType.IN_SITU, speciesId);
        verify(this.rawDataCountDAO).getStoredCount(DAODataType.RNA_SEQ, speciesId);
        verify(this.rawDataCountDAO).getStoredCount(DAODataType.SC_RNA_SEQ, speciesId);
        //The counts are not computed
        verifyNoMoreInteractions(this.rawDataCountDAO);
    }

    @Test
    public void shouldUseStoredCountsWithoutFiltering() {
        this.mockStoredCounts(null);
        this.checkStoredCountsUsed(this.createLoader(Set.of()), null);
    }

    @Test
    public void shouldUseStoredCountsWhenOnlyOneSpeciesIsRequested() {
        this.mockStoredCounts(SPECIES_ID);
        this.checkStoredCountsUsed(this.createLoader(
                Set.of(new DAORawDataFilter(Set.of(SPECIES_ID), null, null, null, null))), SPECIES_ID);
    }

    @Test
    public void shouldReturnOnlyRequestedStoredCounts() {
        this.mockStoredCounts(null);
        RawDataLoader loader = this.createLoader(Set.of());

        assertEquals(new RnaSeqCountContainer(11, null, null, null),
                loader.loadDataCount(EnumSet.of(InformationType.EXPERIMENT),
                        RawDataDataType.getRawDataDataType(DataType.RNA_SEQ)));
        assertEquals(new RnaSeqCountContainer(11, 12, 13, null),
                loader.loadDataCount(EnumSet.of(InformationType.EXPERIMENT, InformationType.ASSAY),
                        RawDataDataType.getRawDataDataType(DataType.RNA_SEQ)));
        assertEquals(new InSituCountContainer(1, null, null),
                loader.loadDataCount(EnumSet.of(InformationType.EXPERIMENT),
                        RawDataDataType.getRawDataDataType(DataType.IN_SITU)));
        assertEquals(new InSituCountContainer(null, null, 3L),
                loader.loadDataCount(EnumSet.of(InformationType.CALL),
                        RawDataDataType.getRawDataDataType(DataType.IN_SITU)));
    }

    @Test
    public void shouldReturnStoredCountsOfZero() {
        when(this.rawDataCountDAO.getStoredCount(DAODataType.IN_SITU, SPECIES_ID))
        .thenReturn(new RawDataCountContainerTO(0, null, 0L, null, 0));

        assertEquals(new InSituCountContainer(0, 0, 0L),
                this.createLoader(Set.of(new DAORawDataFilter(Set.of(SPECIES_ID), null, null, null, null)))
                .loadDataCount(ALL_INFO_TYPES, RawDataDataType.getRawDataDataType(DataType.IN_SITU)));
    }

    @Test
    public void shouldComputeCountsWithAnyOtherFiltering() {
        Set<Integer> speciesIds = Set.of(SPECIES_ID);
        List<Set<DAORawDataFilter>> allDaoFilters = List.of(
                //experiments, assays, and experiments or assays, with and without species
                Set.of(new DAORawDataFilter(speciesIds, Set.of("exp"), null, null, null)),
                Set.of(new DAORawDataFilter(speciesIds, null, Set.of("assay"), null, null)),
                Set.of(new DAORawDataFilter(speciesIds, null, null, Set.of("expOrAssay"), null)),
                Set.of(new DAORawDataFilter(Set.of("exp"), null, null, null)),
                //usedInPropagatedCalls, with and without species
                Set.of(new DAORawDataFilter(speciesIds, null, null, null, true)),
                Set.of(new DAORawDataFilter(speciesIds, null, null, null, false)),
                Set.of(new DAORawDataFilter(null, null, null, null, null, true)),
                //genes and conditions
                Set.of(new DAORawDataFilter(Set.of(1), null, null)),
                Set.of(new DAORawDataFilter(null, Set.of(1), null)),
                //several species
                Set.of(new DAORawDataFilter(Set.of(SPECIES_ID, 10090), null, null, null, null)),
                Set.of(new DAORawDataFilter(speciesIds, null, null, null, null),
                        new DAORawDataFilter(Set.of(10090), null, null, null, null)));

        for (Set<DAORawDataFilter> daoFilters: allDaoFilters) {
            this.mockRawDataCountDAO();
            when(this.rawDataCountDAO.getRnaSeqCount(daoFilters, false, true, true, true, true))
            .thenReturn(new RawDataCountContainerTO(31, 33, 34L, 32, null));
            when(this.rawDataCountDAO.getRnaSeqCount(daoFilters, true, true, true, true, true))
            .thenReturn(new RawDataCountContainerTO(41, 43, 44L, 42, null));
            when(this.rawDataCountDAO.getInSituCount(daoFilters, true, false, true, true))
            .thenReturn(new RawDataCountContainerTO(51, null, 53L, null, 52));
            RawDataLoader loader = this.createLoader(daoFilters);

            assertEquals("Filters: " + daoFilters, new RnaSeqCountContainer(31, 32, 33, 34L),
                    loader.loadDataCount(ALL_INFO_TYPES,
                            RawDataDataType.getRawDataDataType(DataType.RNA_SEQ)));
            assertEquals("Filters: " + daoFilters, new RnaSeqCountContainer(41, 42, 43, 44L),
                    loader.loadDataCount(ALL_INFO_TYPES,
                            RawDataDataType.getRawDataDataType(DataType.SC_RNA_SEQ)));
            assertEquals("Filters: " + daoFilters, new InSituCountContainer(51, 52, 53L),
                    loader.loadDataCount(ALL_INFO_TYPES,
                            RawDataDataType.getRawDataDataType(DataType.IN_SITU)));
            verify(this.rawDataCountDAO, never()).getStoredCount(any(), any());
        }
    }

    @Test
    public void shouldFailWhenStoredCountsAreMissing() {
        DAOException missingCounts = new DAOException("0 rows instead of 1");
        when(this.rawDataCountDAO.getStoredCount(any(), any())).thenThrow(missingCounts);

        for (Set<DAORawDataFilter> daoFilters: List.of(
                Set.<DAORawDataFilter>of(),
                Set.of(new DAORawDataFilter(Set.of(SPECIES_ID), null, null, null, null)))) {
            RawDataLoader loader = this.createLoader(daoFilters);
            for (DataType dataType: DataType.values()) {
                try {
                    loader.loadDataCount(ALL_INFO_TYPES, RawDataDataType.getRawDataDataType(dataType));
                    fail("An exception should be thrown when the stored counts are missing for "
                            + dataType + ", filters: " + daoFilters);
                } catch (DAOException e) {
                    assertSame(missingCounts, e);
                }
            }
        }
        //The counts must not be computed instead
        verify(this.rawDataCountDAO, never()).getRnaSeqCount(any(), any(), anyBoolean(), anyBoolean(),
                anyBoolean(), anyBoolean());
        verify(this.rawDataCountDAO, never()).getInSituCount(any(), anyBoolean(), anyBoolean(),
                anyBoolean(), anyBoolean());
    }

    @Test
    public void shouldReturnZeroWithoutQueryWhenNoConditionMatches() {
        //null DAO filters mean that no condition matches the request, while empty DAO filters
        //mean that there is no filtering
        RawDataLoader loader = this.createLoader(null);

        assertEquals(new InSituCountContainer(0, 0, 0L),
                loader.loadDataCount(ALL_INFO_TYPES, RawDataDataType.getRawDataDataType(DataType.IN_SITU)));
        assertEquals(new RnaSeqCountContainer(0, 0, 0, 0L),
                loader.loadDataCount(ALL_INFO_TYPES, RawDataDataType.getRawDataDataType(DataType.RNA_SEQ)));
        verifyNoMoreInteractions(this.rawDataCountDAO);
    }
}
