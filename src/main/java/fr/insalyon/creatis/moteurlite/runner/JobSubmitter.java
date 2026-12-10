package fr.insalyon.creatis.moteurlite.runner;

import java.net.URI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import fr.insalyon.creatis.boutiques.model.Input;
import fr.insalyon.creatis.gasw.Gasw;
import fr.insalyon.creatis.gasw.GaswException;
import fr.insalyon.creatis.gasw.GaswInput;
import fr.insalyon.creatis.gasw.GaswInputFactory;
import fr.insalyon.creatis.gasw.GaswConfiguration;
import fr.insalyon.creatis.moteurlite.MoteurLite;
import fr.insalyon.creatis.moteurlite.MoteurLiteConfiguration;
import fr.insalyon.creatis.moteurlite.MoteurLiteConstants;
import fr.insalyon.creatis.moteurlite.MoteurLiteException;
import fr.insalyon.creatis.moteurlite.util.DownloadUtils;

public class JobSubmitter extends Thread {
    private static final Logger logger = LoggerFactory.getLogger(MoteurLite.class);

    private final Gasw gasw;
    private final String applicationName;
    private final List<Map<String, String>> allInvocationsInputs;
    private final Map<String, Input> boutiquesInputs;
    private final Map<URI, String> fileInputFilenames;

    public JobSubmitter(MoteurLiteConfiguration config, Gasw gasw, String applicationName,
            List<Map<String, String>> allInvocationsInputs, Map<String, Input> boutiquesInputs,
            Map<URI, String> fileInputFilenames) {
        this.gasw = gasw;
        this.applicationName = applicationName;
        this.allInvocationsInputs = allInvocationsInputs;
        this.boutiquesInputs = boutiquesInputs;
        this.fileInputFilenames = fileInputFilenames;
    }

    @Override
    public void run() {
        try {
            createJobs();
        } catch (MoteurLiteException e) {
            logger.error("An exception occured while submitting jobs!", e);
        }
    }

    private void createJobs() throws MoteurLiteException {
        for (Map<String, String> invocationInputs : allInvocationsInputs) {
            if (isInterrupted()) {
                break;
            }
            URI resultsDirectoryURI = null;
            List<URI> downloads = new ArrayList<>();
            Map<String, String> finalInvocationInputs = new HashMap<>();

            for (String inputId : invocationInputs.keySet()) {
                String inputValue = invocationInputs.get(inputId);
                if (MoteurLiteConstants.RESULTS_DIRECTORY.equals(inputId)) {
                    resultsDirectoryURI = DownloadUtils.getURI(inputValue, true).get();
                } else {
                    if (Input.Type.FILE.equals(boutiquesInputs.get(inputId).getType())) {
                        Optional<URI> uri = DownloadUtils.getURI(inputValue, false);
                        Optional<String> filename = uri.map(fileInputFilenames::get);
                        if (filename.isPresent()) {
                            inputValue = filename.get();
                            downloads.add(uri.get());
                        }
                    }
                    finalInvocationInputs.put(inputId, inputValue);
                }
            }

            String invocationString = convertMapToJson(finalInvocationInputs, boutiquesInputs);
            String jobId = GaswInputFactory.generateJobId(applicationName);
            submit(applicationName, downloads, resultsDirectoryURI, invocationString, jobId);
        }
    }

    private void submit(String applicationName, List<URI> downloads, URI resultsDirectoryURI, String invocationString, String jobId) throws MoteurLiteException {
        try {
            GaswInput gaswInput = GaswInputFactory.build(applicationName, applicationName, downloads, resultsDirectoryURI,
                    invocationString, jobId, GaswConfiguration.getInstance().getDefaultResource());
            gasw.submit(gaswInput);
        } catch (GaswException e) {
            logger.error("Error submitting gasw job", e);
            throw new MoteurLiteException("Error submitting gasw job", e);
        }
    }

    private String convertMapToJson(Map<String, String> invocationInputs, Map<String, Input> boutiquesInputs) {
        ObjectMapper mapper = new ObjectMapper();
        ObjectNode jsonNode = mapper.createObjectNode();

        for (String inputId : invocationInputs.keySet()) {
            String value = invocationInputs.get(inputId);
            Input input = boutiquesInputs.get(inputId);
            Input.Type type = input.getType();

            if (type == Input.Type.NUMBER) {
                if (input.getInteger() != null && input.getInteger()) {
                    jsonNode.put(inputId, Integer.parseInt(value));
                } else {
                    jsonNode.put(inputId, Float.parseFloat(value));
                }
            } else if (type == Input.Type.FLAG) {
                jsonNode.put(inputId, Boolean.parseBoolean(value));
            } else {
                jsonNode.put(inputId, value);
            }
        }
        return jsonNode.toString();
    }
}
