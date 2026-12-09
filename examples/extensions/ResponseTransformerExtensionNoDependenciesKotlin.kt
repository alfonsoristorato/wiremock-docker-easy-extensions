package wdee.examples

import com.github.tomakehurst.wiremock.extension.ResponseTransformerV2
import com.github.tomakehurst.wiremock.http.Response
import com.github.tomakehurst.wiremock.stubbing.ServeEvent

class ResponseTransformerExtensionNoDependenciesKotlin : ResponseTransformerV2 {
    override fun transform(
        response: Response,
        serveEvent: ServeEvent,
    ): Response =
        Response
            .Builder()
            .status(response.status)
            .headers(response.headers)
            .body("Response from ${this.javaClass.simpleName}")
            .build()

    override fun getName(): String = this.javaClass.simpleName

    override fun applyGlobally(): Boolean = false
}
