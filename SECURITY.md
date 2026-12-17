# Security and data handling

This is a single-user journal. The token grants access to every record. This source is public; keep each deployment and its journal data private.

## Deployment

- Store WORKOUT_ACCESS_TOKEN in Worker secrets. Workers AI uses a binding. Keep the Cloudflare login and Android signing material outside Git.
- Use HTTPS. The web client uses a host-only session cookie. Android stores the access token encrypted with Android Keystore.
- Verify requests without a session or token cannot read or change the journal. Test edits and deletes with dummy entries.
- Check the exact DNS target assigned to the separate proxy before touching the workout subdomain. Leave the root domain and nameservers alone.
- Review the provider's handling of meal photos before enabling estimation. Only submit images you intend to share with that provider.

## Incident response

Rotate exposed tokens at the provider, update the clients, and check unauthorized requests are rejected. If a signing key may have leaked, stop distributing builds while assessing recovery. Keep an encrypted offline backup of the original signing key and password in separate secure storage. Do not uninstall to troubleshoot sync.

## Bug reports

Public issue reports must use dummy data. Include the app version, device OS, selected day, whether the entry was saved, and a reproduction using dummy values. Omit tokens, personal logs, authorization URLs, full environment dumps and private photos.
