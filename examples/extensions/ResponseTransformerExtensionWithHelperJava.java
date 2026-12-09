package wdee.examples;

import com.github.tomakehurst.wiremock.extension.ResponseTransformerV2;
import com.github.tomakehurst.wiremock.http.Response;
import com.github.tomakehurst.wiremock.stubbing.ServeEvent;
import wdee.examples.helpers.ResponseMessage;

public class ResponseTransformerExtensionWithHelperJava implements ResponseTransformerV2 {
    @Override
    public Response transform(Response response, ServeEvent serveEvent) {
        return new Response.Builder()
                .status(response.getStatus())
                .headers(response.getHeaders())
                .body(new ResponseMessage(getName()).text())
                .build();
    }

    @Override
    public String getName() {
        return this.getClass().getSimpleName();
    }

    @Override
    public boolean applyGlobally() {
        return false;
    }
}
