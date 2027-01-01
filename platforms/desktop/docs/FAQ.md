# Audify desktop FAQ

## Linux no sound

If Audify reports that the audio bridge is unavailable, first confirm that your desktop audio service is running. Most current Linux desktops use PipeWire; some still use PulseAudio.

1. Check that another application can play audio through the same output device.
2. Open your desktop sound settings and confirm the intended output is selected and not muted.
3. If the audio service was restarted or the output device changed while Audify was open, restart Audify and try playback again.
4. If the issue persists, open an issue in the [Audify repository](https://github.com/sachit1751-art/Audify/issues) and include your Linux distribution and audio server.

## No sound output

1. Confirm that another application can play audio through the selected device.
2. Check the operating system's volume mixer and make sure Audify is not muted or assigned to a disconnected output.
3. Select the correct output device in the operating system, then restart playback in Audify.
4. If only one music provider is affected, check that provider's connection before changing system audio settings.

## Spotify playback keys

Spotify controls access to the playback keys required by third-party clients. Audify cannot grant or override that access. If Spotify does not make playback keys available to an account, direct Spotify playback may not work in Audify even when sign-in succeeds.

Check that the Spotify account is eligible for the playback features it is using, update Audify, and retry the connection. Where available, Audify can offer the separate Soloist playback setup. Do not share account passwords, cookies or tokens in a support request.

## Sign-in window

Audify uses the platform's embedded web engine for provider sign-in. On Windows, make sure the Microsoft Edge WebView2 Runtime is installed. On Linux, install the WebKitGTK runtime required by your distribution. macOS uses its built-in WebKit framework.

If the sign-in window remains blank, update the web runtime, check whether a firewall or DNS filter blocks the provider's sign-in page, and retry. Do not share passwords, session cookies, or authentication tokens in a support issue.
