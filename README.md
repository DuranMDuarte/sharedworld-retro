# SharedWorld Retro

An unofficial backport of [SharedWorld](https://github.com/pmarinroig/sharedworld), bringing the original mod to legacy versions of Minecraft.

## About

SharedWorld Retro aims to bring the functionality of the original SharedWorld mod to older Minecraft versions, adapting its code and dependencies to maintain compatibility with legacy versions of Minecraft Forge.

This is an independent community project and is not an official continuation of the original mod.

## Install

SharedWorld Retro targets the following Minecraft versions:

- Minecraft `1.12.2` (Forge)
- Minecraft `1.7.10` (Forge)

To use it, install:

- SharedWorld Retro
- [e4mc-retro](https://github.com/xhyrom/e4mc-retro)

## Usage

The goal of this backport is to preserve the original SharedWorld experience, allowing players to keep a Minecraft world going with friends without running a dedicated server.

Some features or integrations may differ from the original version due to compatibility limitations.

Refer to the original SharedWorld documentation for additional information about its functionality.

## AI-Assisted Development

This project was developed with assistance from **Claude (Anthropic)**.

AI assistance was used for code generation, adaptation, refactoring, and compatibility work required to backport the original mod.

Generated and modified code is subject to review, integration, and maintenance by the backport maintainer.

AI assistance is disclosed for transparency.

## Credits

- **Original author:** [pmarinroig](https://github.com/pmarinroig) – Creator and original developer of [SharedWorld](https://github.com/pmarinroig/sharedworld).
- **e4mc:** [vgskye](https://github.com/vgskye) – Creator and original developer of [e4mc](https://github.com/vgskye/e4mc-minecraft-architectury).
- **e4mc-retro:** [xhyrom](https://github.com/xhyrom) – Developer of [e4mc-retro](https://github.com/xhyrom/e4mc-retro).
- **Backport maintainer:** DuranMDuarte
- **Backport tester:** Sr_VitorB
- **AI development assistance:** Claude by Anthropic.

All credit for the original SharedWorld project belongs to its original creator.

## Original Project

The original SharedWorld project can be found here:

[SharedWorld – GitHub](https://github.com/pmarinroig/sharedworld)

For the original mod's website, privacy policy, and terms of service, visit:

- [Official Website](https://sharedworld.net)
- [Privacy Policy](https://sharedworld.net/privacy)
- [Terms of Service](https://sharedworld.net/terms)

## Support and backend

This build talks to the SharedWorld backend (`https://api.sharedworld.net`) as-is and identifies itself with
`x-sharedworld-version: 0.5.4+retro-<version>`. The original author does not support this backport, and backend
changes may break this older client. Override the backend with `-Dsharedworld.backendUrl=...` if needed.

## Contributing

Contributions are welcome.

Please make sure your contributions are compatible with the target Minecraft and Forge versions.

## GitHub Issues

This is an independent community backport maintained in free time. A bit of effort on your end helps a lot:

- First try updating the mod to see if the issue is resolved.
- Include relevant information, like Minecraft version, Forge version, mod version, and logs.
- If your issue concerns the original mod rather than the backport, consider reporting it to the original repository.

## License

This project retains the original project's [MIT](./LICENSE) License.
