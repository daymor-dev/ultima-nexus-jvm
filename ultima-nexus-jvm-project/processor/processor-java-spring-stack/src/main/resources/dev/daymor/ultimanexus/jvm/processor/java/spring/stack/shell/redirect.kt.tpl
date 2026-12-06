package {{androidPackage}}

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import dev.daymor.ultimanexus.kmp.shell.RedirectUri

/**
 * Receives the address the browser was sent to after a provider sign-in, and returns to the application.
 *
 * Written once by the shell generator and yours from then on. Anything that is not exactly the registered redirect is
 * ignored: any app or page can start this activity with an address of its choosing.
 */
public class AuthRedirectActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)

        val address = intent?.data
        if (address != null && RedirectUri.matches(address.toString(), REDIRECT_URI)) {
            (application as {{name}}Application).authorizationBrowser.onRedirect(address)
        }
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        )
        finish()
    }

    private companion object {

        const val REDIRECT_URI = "{{redirect}}"
    }
}
