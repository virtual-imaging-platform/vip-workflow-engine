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

public class HttpInputsService {


    private static final Logger logger = LoggerFactory.getLogger(HttpInputsService.class);
    private int maxSize;
    private ArrayList<String> validDomains;

    public HttpInputsService(int maxSize, ArrayList<String> validDomains) {
        this.maxSize = maxSize;
        this.validDomains = validDomains;
    }

    public void checkHttpDownloadsAndUpdateFilenames(
            Map<String, List<String>> inputMap,
            Map<String, Input> boutiquesInputs,
            Map<URI, String> httpDownloadsFilenames) throws MoteurLiteException {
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
                    httpDownloadsFilenames.put(uri,
                            DownloadUtils.resolveRemoteFilename(uri, maxSize)
                                    .orElse(Paths.get(uri.getPath()).getFileName().toString()));
                } else {
                    httpDownloadsFilenames.put(uri, Paths.get(uri.getPath()).getFileName().toString());
                }
            }
        }
    }

}
