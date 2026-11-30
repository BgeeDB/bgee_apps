package org.bgee.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import javax.servlet.http.HttpServletResponse;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.bgee.TestAncestor;
import org.bgee.controller.CommandTopAnat.GeneListResponse;
import org.bgee.controller.CommandTopAnat.JobResponse;
import org.bgee.controller.exception.InvalidRequestException;
import org.bgee.controller.user.User;
import org.bgee.controller.utils.MailSender;
import org.bgee.model.ServiceFactory;
import org.bgee.model.job.Job;
import org.bgee.model.job.JobService;
import org.bgee.model.source.Source;
import org.bgee.model.anatdev.DevStage;
import org.bgee.model.anatdev.DevStageService;
import org.bgee.model.gene.Gene;
import org.bgee.model.gene.GeneBioType;
import org.bgee.model.gene.GeneService;
import org.bgee.model.species.Species;
import org.bgee.model.species.SpeciesService;
import org.bgee.model.topanat.TopAnatParams;
import org.bgee.model.topanat.TopAnatService.Background;
import org.bgee.model.expressiondata.baseelements.DecorrelationType;
import org.bgee.view.TopAnatDisplay;
import org.bgee.view.ViewFactory;
import org.junit.Test;

/**
 * Unit tests for {@link CommandTopAnat}.
 * 
 * @author  Valentine Rech de Laval
 * @version Bgee 14, Mar. 2017
 * @since   Bgee 13, Nov. 2015
 */
public class CommandTopAnatTest extends TestAncestor {

    private final static Logger log = 
            LogManager.getLogger(CommandTopAnatTest.class.getName());

    @Override
    protected Logger getLogger() {
        return log;
    }

    /**
     * Test {@link CommandTopAnat#processRequest()} for a gene list validation
     * @throws Exception 
     */
    @Test
    public void shouldProcessRequestGeneValidation() throws Exception {
        
        //mock Services
        ServiceFactory serviceFac = mock(ServiceFactory.class);
        JobService jobService = mock(JobService.class);
        User user = mock(User.class);
        
        GeneService geneService = mock(GeneService.class);
        when(serviceFac.getGeneService()).thenReturn(geneService);
        
        DevStageService devStageService = mock(DevStageService.class);
        when(serviceFac.getDevStageService()).thenReturn(devStageService);
        
        SpeciesService speciesService = mock(SpeciesService.class);
        when(serviceFac.getSpeciesService()).thenReturn(speciesService);

        //mock data returned by Services
        List<String> fgSubmittedGeneIds = Arrays.asList("OtherID3");

        TreeSet<String> fgNotSelectedGeneIdSet = new TreeSet<>();
        Integer fgSelectedSpeciesId = 10090;
        Species fgSelectedSpecies = new Species(fgSelectedSpeciesId);

        List<String> bgSubmittedGeneIds = Arrays.asList("ID1", "OtherID2", "ID3", "ID4");
        TreeSet<String> bgNotSelectedGeneIdSet = new TreeSet<>(Arrays.asList("ID3"));
        Integer bgSelectedSpeciesId = 9606;
        Species bgSelectedSpecies = new Species(9606);

        List<Gene> fgGenes = Arrays.asList(new Gene("ID3", fgSelectedSpecies, new GeneBioType("type1")));
        Map<String, Set<Gene>> mapFg = new HashMap<>();
        mapFg.put("OtherID3", new HashSet<>(Arrays.asList(
                new Gene("ID3", fgSelectedSpecies, new GeneBioType("type1")))));
        when(geneService.loadGenesByAnyId(new TreeSet<>(fgSubmittedGeneIds), false)).thenReturn(mapFg.entrySet().stream());

        List<Gene> bgGenes = Arrays.asList(
                new Gene("ID1", bgSelectedSpecies, new GeneBioType("type1")),
                new Gene("ID2", bgSelectedSpecies, new GeneBioType("type1")),
                new Gene("ID3", fgSelectedSpecies, new GeneBioType("type1")));
        Map<String, Set<Gene>> mapBg = new HashMap<>();
        mapBg.put("ID1", new HashSet<>(Arrays.asList(new Gene("ID1", bgSelectedSpecies, new GeneBioType("type1")))));
        mapBg.put("OtherID2", new HashSet<>(Arrays.asList(new Gene("ID2", bgSelectedSpecies, new GeneBioType("type1")))));
        mapBg.put("ID3", new HashSet<>(Arrays.asList(new Gene("ID3", fgSelectedSpecies, new GeneBioType("type1")))));
        mapBg.put("ID4", new HashSet<>());
        when(geneService.loadGenesByAnyId(new TreeSet<>(bgSubmittedGeneIds), false)).thenReturn(mapBg.entrySet().stream());

        when(geneService.loadGenesByIds(new TreeSet<>(fgSubmittedGeneIds))).thenReturn(fgGenes.stream());
        when(geneService.loadGenesByIds(new TreeSet<>(bgSubmittedGeneIds))).thenReturn(bgGenes.stream());
        TreeSet<String> fgUndeterminedGeneIds = new TreeSet<>();
        TreeSet<String> bgUndeterminedGeneIds = new TreeSet<>(Arrays.asList("ID4"));

        Set<DevStage> devStages = new HashSet<>(Arrays.asList(
                new DevStage("25", "embryo", "embryo desc", 2, 3, 2, false, true),
                new DevStage("26", "adult", "adult desc", 4, 5, 2, false, true)));
        when(devStageService.loadGroupingDevStages(
                Arrays.asList(fgSelectedSpeciesId), 2))
            .thenReturn(devStages);
        when(devStageService.loadGroupingDevStages(
                Arrays.asList(bgSelectedSpeciesId), 2))
            .thenReturn(devStages);

        List<Species> fgSpecies = Arrays.asList(
                new Species(10090, "mouse", "", "Mus", "musculus", "genome10090", "assembly10090", new Source(1), null, null, null, null, null));
        when(speciesService.loadSpeciesByIds(new HashSet<>(Arrays.asList(10090)), false))
            .thenReturn(new HashSet<>(fgSpecies));

        List<Species> bgSpecies = Arrays.asList(
                new Species(9606, "human", "", "Homo", "sapiens", "genome9606", "assembly9606", new Source(1), null, null, null, null, null),
                new Species(10090, "mouse", "", "Mus", "musculus", "genome10090", "assembly10090", new Source(1), null, null, null, null, null));
        when(speciesService.loadSpeciesByIds(new HashSet<>(Arrays.asList(9606, 10090)), false))
            .thenReturn(new HashSet<>(bgSpecies)).thenReturn(new HashSet<>(bgSpecies));

        //mock view
        ViewFactory viewFac = mock(ViewFactory.class);
        TopAnatDisplay display = mock(TopAnatDisplay.class);
        when(viewFac.getTopAnatDisplay()).thenReturn(display);
        //mock mail
        MailSender mailSender = mock(MailSender.class);
        
        // Launch tests
        RequestParameters params = new RequestParameters();
        params.setPage(RequestParameters.PAGE_TOP_ANAT);
        params.setAction(RequestParameters.ACTION_TOP_ANAT_GENE_VALIDATION);
        params.addValues(params.getUrlParametersInstance().getParamBackgroundList(), bgSubmittedGeneIds);
        params.addValues(params.getUrlParametersInstance().getParamForegroundList(), fgSubmittedGeneIds);
        log.info("Generated query URL: " + params.getRequestURL());

        CommandTopAnat controller = new CommandTopAnat(mock(HttpServletResponse.class),
                params, mock(BgeeProperties.class), viewFac, serviceFac, jobService, user, 
                null, mailSender);
        controller.processRequest();

        LinkedHashMap<Integer, Long> fgSpToGeneCount = new LinkedHashMap<>();
        fgSpToGeneCount.put(fgSpecies.get(0).getId(), 1L);

        LinkedHashMap<Integer, Long> bgSpToGeneCount = new LinkedHashMap<>();
        bgSpToGeneCount.put(bgSpecies.get(0).getId(), 2L);
        bgSpToGeneCount.put(bgSpecies.get(1).getId(), 1L);
        bgSpToGeneCount.put(-1, 1L);
        
        TreeMap<Integer, Species> fgDetectedSpecies = new TreeMap<>();
        fgDetectedSpecies.put(fgSpecies.get(0).getId(), fgSpecies.get(0));

        TreeMap<Integer, Species> bgDetectedSpecies = new TreeMap<>();
        bgDetectedSpecies.put(bgSpecies.get(0).getId(), bgSpecies.get(0));
        bgDetectedSpecies.put(bgSpecies.get(1).getId(), bgSpecies.get(1));
        
        GeneListResponse response1 = new GeneListResponse(
                fgSpToGeneCount, fgDetectedSpecies, fgSelectedSpeciesId, 
                devStages, fgNotSelectedGeneIdSet, fgUndeterminedGeneIds);
        GeneListResponse response2 = new GeneListResponse(
                bgSpToGeneCount, bgDetectedSpecies, bgSelectedSpeciesId, 
                devStages, bgNotSelectedGeneIdSet, bgUndeterminedGeneIds);
        LinkedHashMap<String, Object> data = new LinkedHashMap<>();
        data.put(params.getUrlParametersInstance().getParamForegroundList().getName(),
                response1);
        data.put(params.getUrlParametersInstance().getParamBackgroundList().getName(),
                response2);
        
        //The message only tells the genes of the species selected, the data holding the details
        verify(display).sendGeneListReponse(data, 
                "1 IDs provided: 1 unique gene found in mouse\n" +
                "4 IDs provided: 2 unique genes found in human");
    }
    
    /**
     * Test {@link CommandTopAnat#processRequest()} for a job tracking.
     * @throws Exception 
     */
    @Test
    public void shouldProcessRequestJobTracking() throws Exception {

        Integer jobId = 10;
        String keyParam="ab3d";

        //mock Services
        ServiceFactory serviceFac = mock(ServiceFactory.class);
        JobService jobService = mock(JobService.class);
        
        Job job = mock(Job.class);
        when(jobService.getJob(jobId)).thenReturn(job);
        when(job.isTerminated()).thenReturn(true);
        User user = mock(User.class);

        GeneService geneService = mock(GeneService.class);
        when(serviceFac.getGeneService()).thenReturn(geneService);
        
        DevStageService devStageService = mock(DevStageService.class);
        when(serviceFac.getDevStageService()).thenReturn(devStageService);
        
        SpeciesService speciesService = mock(SpeciesService.class);
        when(serviceFac.getSpeciesService()).thenReturn(speciesService);

        //mock data returned by Services
        
        //mock view
        ViewFactory viewFac = mock(ViewFactory.class);
        TopAnatDisplay display = mock(TopAnatDisplay.class);
        when(viewFac.getTopAnatDisplay()).thenReturn(display);
        //mock mail
        MailSender mailSender = mock(MailSender.class);
        
        // Launch tests
        RequestParameters params = new RequestParameters();
        params.setPage(RequestParameters.PAGE_TOP_ANAT);
        params.setAction(RequestParameters.ACTION_TOP_ANAT_TRACKING_JOB);
        params.addValue(params.getUrlParametersInstance().getParamJobId(), jobId);
        params.addValue(params.getUrlParametersInstance().getParamData(), keyParam);
        log.info("Generated query URL: " + params.getRequestURL());

        CommandTopAnat controller = new CommandTopAnat(mock(HttpServletResponse.class),
                params, mock(BgeeProperties.class), viewFac, serviceFac, jobService, user, 
                null, mailSender);
        controller.processRequest();

        JobResponse response = new JobResponse(jobId, "UNDEFINED", keyParam);
        LinkedHashMap<String, Object> data = new LinkedHashMap<>();
        data.put("jobResponse", response);
        
        verify(display).sendTrackingJobResponse(data, "Job is UNDEFINED");

        when(job.isTerminated()).thenReturn(false);
        controller.processRequest();
        response = new JobResponse(jobId, "RUNNING", keyParam);
        data = new LinkedHashMap<>();
        data.put("jobResponse", response);
        
        verify(display).sendTrackingJobResponse(data, "Job is RUNNING");
    }

    /**
     * Test {@link CommandTopAnat#checkAndGetBackground(boolean)}: the background gene IDs
     * submitted are a custom background, unless a background of Bgee is requested.
     */
    @Test
    public void shouldCheckAndGetBackground() throws Exception {
        assertNull("With no background requested and no background gene IDs, the default one",
                this.topAnatCommand(null).checkAndGetBackground(false));
        assertEquals("Background gene IDs with no background requested are a custom background",
                Background.CUSTOM, this.topAnatCommand(null).checkAndGetBackground(true));
        assertEquals("Incorrect custom background", Background.CUSTOM,
                this.topAnatCommand(Background.CUSTOM).checkAndGetBackground(true));
        assertEquals("The background gene IDs are ignored with a background of Bgee",
                Background.POLY_A, this.topAnatCommand(Background.POLY_A).checkAndGetBackground(true));
        assertThrows("A custom background requires background gene IDs",
                InvalidRequestException.class,
                () -> this.topAnatCommand(Background.CUSTOM).checkAndGetBackground(false));
    }
    /**
     * @param background    The {@code Background} requested, {@code null} for none.
     * @return              A {@code CommandTopAnat} processing a request for {@code background}.
     */
    private CommandTopAnat topAnatCommand(Background background) throws Exception {
        RequestParameters params = new RequestParameters();
        params.setPage(RequestParameters.PAGE_TOP_ANAT);
        if (background != null) {
            params.addValue(params.getUrlParametersInstance().getParamBackgroundType(),
                    background.getStringRepresentation());
        }
        return new CommandTopAnat(mock(HttpServletResponse.class), params,
                mock(BgeeProperties.class), mock(ViewFactory.class), mock(ServiceFactory.class),
                mock(JobService.class), mock(User.class), null, mock(MailSender.class));
    }

    /**
     * Test {@link CommandTopAnat#loadTopAnatParams()} with no decorrelation type and no node size
     * requested: the analyses get the default ones, and the background gene IDs submitted are
     * compared with the default node size.
     */
    @Test
    public void shouldLoadTopAnatParamsWithTheDefaults() throws Exception {
        List<TopAnatParams> params = this.topAnatCommand(List.of("ID1", "ID2"), null)
                .loadTopAnatParams();
        assertEquals("A single analysis should be requested", 1, params.size());
        assertEquals("Incorrect default decorrelation type", DecorrelationType.NONE,
                params.get(0).getDecorrelationType());
        assertEquals("Incorrect default node size",
                TopAnatParams.NODE_SIZE_DEFAULT, (int) params.get(0).getNodeSize());

        //Fewer background genes than the default node size: no result can be obtained
        assertThrows("A background smaller than the default node size should be rejected",
                InvalidRequestException.class,
                () -> this.topAnatCommand(List.of("ID1", "ID2"), List.of("ID1", "ID2", "ID3"))
                .loadTopAnatParams());
    }

    /**
     * Test that {@link CommandTopAnat#loadTopAnatParams()} requests analyses without
     * decorrelation, whatever the decorrelation type requested.
     */
    @Test
    public void shouldRunWithoutDecorrelation() throws Exception {
        for (DecorrelationType decorrelationType: EnumSet.allOf(DecorrelationType.class)) {
            assertEquals("No decorrelation should be run: " + decorrelationType,
                    DecorrelationType.NONE,
                    this.topAnatCommand(List.of("ID1", "ID2"), null, decorrelationType)
                    .loadTopAnatParams().get(0).getDecorrelationType());
        }
    }
    /**
     * @param fgGeneIds The IDs of the genes of interest submitted.
     * @param bgGeneIds The background gene IDs submitted, {@code null} for none.
     * @return          A {@code CommandTopAnat} processing a request submitting them, with
     *                  no other parameter, all the genes belonging to the human species.
     */
    private CommandTopAnat topAnatCommand(List<String> fgGeneIds, List<String> bgGeneIds)
            throws Exception {
        return this.topAnatCommand(fgGeneIds, bgGeneIds, null);
    }
    /**
     * @param fgGeneIds         The IDs of the genes of interest submitted.
     * @param bgGeneIds         The background gene IDs submitted, {@code null} for none.
     * @param decorrelationType The {@code DecorrelationType} requested, {@code null} for none.
     * @return                  A {@code CommandTopAnat} processing a request submitting them,
     *                          with no other parameter, all the genes belonging to the human
     *                          species.
     */
    private CommandTopAnat topAnatCommand(List<String> fgGeneIds, List<String> bgGeneIds,
            DecorrelationType decorrelationType) throws Exception {
        Species species = new Species(9606, "human", "", "Homo", "sapiens", "genome9606",
                "assembly9606", new Source(1), null, null, null, null, null);
        ServiceFactory serviceFactory = mock(ServiceFactory.class);
        GeneService geneService = mock(GeneService.class);
        when(serviceFactory.getGeneService()).thenReturn(geneService);
        //A new stream at each call: the same genes are loaded several times
        when(geneService.loadGenesByAnyId(any(), eq(false))).thenAnswer(invocation ->
                invocation.<Collection<String>>getArgument(0).stream().map(id -> Map.entry(id,
                        Set.of(new Gene(id, species, new GeneBioType("type1"))))));
        SpeciesService speciesService = mock(SpeciesService.class);
        when(serviceFactory.getSpeciesService()).thenReturn(speciesService);
        when(speciesService.loadSpeciesByIds(any(), eq(false))).thenReturn(Set.of(species));
        DevStageService devStageService = mock(DevStageService.class);
        when(serviceFactory.getDevStageService()).thenReturn(devStageService);
        when(devStageService.loadGroupingDevStages(any(), eq(2))).thenReturn(Set.of(
                new DevStage("25", "embryo", "embryo desc", 2, 3, 2, false, true)));

        RequestParameters params = new RequestParameters();
        params.setPage(RequestParameters.PAGE_TOP_ANAT);
        params.setAction(RequestParameters.ACTION_TOP_ANAT_SUBMIT_JOB);
        params.addValues(params.getUrlParametersInstance().getParamForegroundList(), fgGeneIds);
        if (bgGeneIds != null) {
            params.addValues(params.getUrlParametersInstance().getParamBackgroundList(), bgGeneIds);
        }
        if (decorrelationType != null) {
            params.addValue(params.getUrlParametersInstance().getParamDecorrelationType(),
                    decorrelationType.getStringRepresentation());
        }
        return new CommandTopAnat(mock(HttpServletResponse.class), params,
                mock(BgeeProperties.class), mock(ViewFactory.class), serviceFactory,
                mock(JobService.class), mock(User.class), null, mock(MailSender.class));
    }
}
