package fr.insalyon.creatis.moteurlite.runner;

import java.net.URI;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import fr.insalyon.creatis.boutiques.model.Input;
import fr.insalyon.creatis.moteurlite.MoteurLiteException;
import fr.insalyon.creatis.moteurlite.util.DownloadUtils;

public class FileInputsService {

    private static final Logger logger = LoggerFactory.getLogger(FileInputsService.class);
    private int maxSize;
    private ArrayList<String> validDomains;

    public FileInputsService(int maxSize, ArrayList<String> validDomains) {
        this.maxSize = maxSize;
        this.validDomains = validDomains;
    }

    public void resolveAndValidateFileInputFilenames(
            Map<String, List<String>> inputMap,
            Map<String, Input> boutiquesInputs,
            Map<URI, String> fileInputFilenames) throws MoteurLiteException {
        for (Entry<String, List<String>> inputEntry : inputMap.entrySet()) {
            Input input = boutiquesInputs.get(inputEntry.getKey());
            if (input == null || !input.getType().equals(Input.Type.FILE)) {
                continue;
            }
            for (String inputValue : inputEntry.getValue()) {
                URI uri = DownloadUtils.getURI(inputValue, true).get();
                if (uri.getPath() == null) {
                    logger.info("Skipping download for file input with no path: {} = {}", input.getId(), inputValue);
                    continue;
                }
                if (uri.getScheme().equalsIgnoreCase("https")
                        || uri.getScheme().equalsIgnoreCase("http")) {
                    if (!validDomains.contains(uri.getHost())) {
                        throw new MoteurLiteException(
                                "Http resource domain not in whitelist for inputId " + input.getId());
                    }
                    if (!fileInputFilenames.containsKey(uri)) {
                        String filename = DownloadUtils.resolveRemoteFilename(uri, maxSize)
                            .orElse(Paths.get(uri.getPath()).getFileName().toString());

                        fileInputFilenames.put(uri, filename);
                    }
                } else {
                    fileInputFilenames.put(uri, Paths.get(uri.getPath()).getFileName().toString());
                }
            }
        }
    }

}
