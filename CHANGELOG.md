# Changelog

All notable changes to this project will be documented in this file. See [standard-version](https://github.com/conventional-changelog/standard-version) for commit guidelines.

### [0.2.14](https://github.com/tks18/pfetl-household/compare/v0.2.13...v0.2.14) (2026-12-06)


### Features 🔥

* **db:** add transfer fee and reporting schema ([ab3d545](https://github.com/tks18/pfetl-household/commit/ab3d5457c68996bfe38c88e9e2998b525bfdcf7a))
* **transfers:** add atomic fees and expense reporting ([149cf44](https://github.com/tks18/pfetl-household/commit/149cf44a799688455b73597785aececa2e4dc681))


### Tests 🧪

* **transfers:** verify fee rollback and reporting ([251c398](https://github.com/tks18/pfetl-household/commit/251c398d227d0308998e1c2ac02091e3ad7ff2d4))


### Docs 📃

* **plan:** record phase 039 fee and reporting verification ([a4d798e](https://github.com/tks18/pfetl-household/commit/a4d798e18ae3a6201db8fcace5613d5cd9502b7f))

### [0.2.13](https://github.com/tks18/pfetl-household/compare/v0.2.12...v0.2.13) (2026-12-06)


### Features 🔥

* **android:** confirm transfer deletion in the editor ([e85c1ac](https://github.com/tks18/pfetl-household/commit/e85c1ac42c4a9b03c7916179e0a0ff4771d85d66))
* **transfers:** void transfer aggregates atomically ([225a463](https://github.com/tks18/pfetl-household/commit/225a46322283865a962457d17909609adb4be00d))


### Tests 🧪

* **android:** refresh the transfer edit screenshot ([1fab302](https://github.com/tks18/pfetl-household/commit/1fab302f1cf465fa2b8b5dec85a0bf2b399dc87e))


### Docs 📃

* **plan:** record phase 038 verification ([6286d5c](https://github.com/tks18/pfetl-household/commit/6286d5c671047e3aebe95c5a985f02553d9152c0))

### [0.2.12](https://github.com/tks18/pfetl-household/compare/v0.2.11...v0.2.12) (2026-12-06)


### Features 🔥

* **android:** support edit mode in transfer entry viewmodel ([d48e92b](https://github.com/tks18/pfetl-household/commit/d48e92bda357d2475b6aecbd58dbca7a286a3110))
* **android:** wire transfer edit UI, navigation, and DI graph ([4994d0f](https://github.com/tks18/pfetl-household/commit/4994d0f8a311b74a21ed554f0a323271df4b8a7a))
* **transactions:** add atomic transfer pair replacement in sqlite ([b1bdc28](https://github.com/tks18/pfetl-household/commit/b1bdc280bb375f61abcb625613c4fc99adccf857))
* **transactions:** add transfer update command and service ([9098d71](https://github.com/tks18/pfetl-household/commit/9098d71a3c9208cb83e94f124c8dba3106c62798))


### Tests 🧪

* **android:** add transfer edit UI, VM, graph, and golden tests ([34f213c](https://github.com/tks18/pfetl-household/commit/34f213cd454262bc91047b04840008572599f522))
* **transactions:** add atomic transfer replacement coverage ([8f179f2](https://github.com/tks18/pfetl-household/commit/8f179f27fd28bf0157aa3e5fa6a83cbd1de22986))


### Docs 📃

* **plan:** mark phase 037 transfer editing complete ([e75ad9a](https://github.com/tks18/pfetl-household/commit/e75ad9aff74c4079dabd400b6a6ab529ce900f6b))

### [0.2.11](https://github.com/tks18/pfetl-household/compare/v0.2.10...v0.2.11) (2026-12-06)


### Features 🔥

* **android:** add transfer entry screen, pickers, and navigation ([36741c1](https://github.com/tks18/pfetl-household/commit/36741c19fc8be7d694b76a8d380b81e40ce7d7f5))
* **android:** add transfer entry state, evaluator, and viewmodel ([548e5ba](https://github.com/tks18/pfetl-household/commit/548e5bab8111f222a75a5cf87f4b55a68016b701))


### Tests 🧪

* **android:** add transfer entry unit, UI, and golden tests ([cd62f81](https://github.com/tks18/pfetl-household/commit/cd62f817b6a1d19def5edc9866da92bc4809a421))


### Docs 📃

* **plan:** mark phase 036 transfer entry complete ([02a54a4](https://github.com/tks18/pfetl-household/commit/02a54a403f003000c72177a17624eecc77e5c367))

### [0.2.10](https://github.com/tks18/pfetl-household/compare/v0.2.9...v0.2.10) (2026-12-06)


### Features 🔥

* **android:** add cross-currency FX UX for income and expense entry ([2f46c5c](https://github.com/tks18/pfetl-household/commit/2f46c5c412282b1107a30ae90ab5827738b840d5))
* **money:** support signed rate derivation for cross-currency facts ([dcc758f](https://github.com/tks18/pfetl-household/commit/dcc758f7f8589d333cad25fc282045d04234704d))
* **transactions:** add cross-currency exchange fact schema and repo ([23fed70](https://github.com/tks18/pfetl-household/commit/23fed70fe3a4c4619b9c77908112948d94764585))
* **transactions:** support cross-currency income and expense posting ([7be5fcd](https://github.com/tks18/pfetl-household/commit/7be5fcd00abbebbeaa6757f216b47736192465b6))


### Tests 🧪

* **android:** verify cross-currency entry UX and golden screenshots ([fd03573](https://github.com/tks18/pfetl-household/commit/fd035732fac57e346f49a79f98ffe84354d767ce))
* **transactions:** verify cross-currency income and expense logic ([349ce09](https://github.com/tks18/pfetl-household/commit/349ce097644e96fc25ec3574bee5d2149ad3135b))


### Docs 📃

* **plan:** document cross-currency income and expense support ([c6270e0](https://github.com/tks18/pfetl-household/commit/c6270e05d29bbcf4045cbf56e87a3821f639cc07))

### [0.2.9](https://github.com/tks18/pfetl-household/compare/v0.2.8...v0.2.9) (2026-12-06)


### Features 🔥

* **money:** derive ExactRate from positive cross-currency amounts ([8d4b5f7](https://github.com/tks18/pfetl-household/commit/8d4b5f76155f0c1cae511504f736e1ccf4e4017d))
* **transfers:** add cross-currency fact schema, domain, and repo ([2416a7b](https://github.com/tks18/pfetl-household/commit/2416a7ba2b241ed6dbaeb505b74f843f84e79682))
* **transfers:** add exact cross-currency transfer facts ([5953ef9](https://github.com/tks18/pfetl-household/commit/5953ef981f29dd80147f6325cca42027086f3a53))


### Tests 🧪

* **transfers:** verify cross-currency facts, rounding, and migration ([342898d](https://github.com/tks18/pfetl-household/commit/342898d37ea290aa4b2d54bca23151bac2a5f2e5))


### Docs 📃

* **plan:** mark phase 035 complete ([335fd6d](https://github.com/tks18/pfetl-household/commit/335fd6d7d084aa150de45f84a2b8d899503fed10))

### [0.2.8](https://github.com/tks18/pfetl-household/compare/v0.2.7...v0.2.8) (2026-12-06)


### Features 🔥

* **transfers:** add validated transfer creation service ([084682c](https://github.com/tks18/pfetl-household/commit/084682c13f339be60e0447e8a1b4bf2af06718d7))


### Tests 🧪

* **transfers:** verify transfer validation, wiring, and balances ([a0b5f4b](https://github.com/tks18/pfetl-household/commit/a0b5f4bd12b0826629b905a6cec319d84396240f))


### Docs 📃

* **plan:** mark phase 034 complete ([4340944](https://github.com/tks18/pfetl-household/commit/4340944c97f9a7940b49f9f678cd51bf11527697))

### [0.2.7](https://github.com/tks18/pfetl-household/compare/v0.2.6...v0.2.7) (2026-12-06)


### Features 🔥

* **android:** add an isolated debug demo ledger ([e49d3fe](https://github.com/tks18/pfetl-household/commit/e49d3febee1390aadde897e08e32167a4d4843ac))


### Tests 🧪

* **android:** verify demo seeding, persistence, and reset ([931e92b](https://github.com/tks18/pfetl-household/commit/931e92bc91e958ca22450579cb712d45c87b4065))


### Docs 📃

* **plan:** add debug demo walkthroughs and retirement ([ff284cf](https://github.com/tks18/pfetl-household/commit/ff284cfda30861f047a1a035437f25bc2c41107d))


### Bug Fixes 🛠

* **expense:** align pickers and save display mode ([325bd4f](https://github.com/tks18/pfetl-household/commit/325bd4ff42a30c28447a35a313bd518801cec400))


### Code Refactoring 🖌

* **android:** share adaptive transaction entry UI ([eae5895](https://github.com/tks18/pfetl-household/commit/eae5895045e2bf037bffae27719e288d0c32dafe))

### [0.2.6](https://github.com/tks18/pfetl-household/compare/v0.2.5...v0.2.6) (2026-12-05)


### Features 🔥

* **db:** add SQLDelight transfer pair schema, migration & repository ([b649280](https://github.com/tks18/pfetl-household/commit/b649280d077cdf736bb02bf661449be1c5df91df))
* **transactions:** add transfer pair domain model & repository port ([67d7b3c](https://github.com/tks18/pfetl-household/commit/67d7b3c11228870979def8f612ae868963d9ca49))


### Tests 🧪

* **transactions:** add transfer pair unit & persistence tests ([427586f](https://github.com/tks18/pfetl-household/commit/427586f959534f46c165d0ae6f06b9cf5a03fff3))


### Docs 📃

* **plan:** mark phase 33 as completed ([00345ff](https://github.com/tks18/pfetl-household/commit/00345ffbc4477398b1f89856ca3e7718a7a3c011))

### [0.2.5](https://github.com/tks18/pfetl-household/compare/v0.2.4...v0.2.5) (2026-12-05)


### Features 🔥

* **android:** add signed expense entry state and validation ([7301259](https://github.com/tks18/pfetl-household/commit/7301259ffb17fa9e64f08d77e48e2fd8b85d7f0e))
* **android:** launch the Material expense editor ([9781518](https://github.com/tks18/pfetl-household/commit/9781518f299ac14fcd829d760a193ea6871e9e16))


### Tests 🧪

* **android:** verify expense entry and device accessibility ([16443d2](https://github.com/tks18/pfetl-household/commit/16443d2b9ad39d8bc32c9a2c1cc7f2af59039bf4))
* **visual:** record expense entry golden references ([2c25827](https://github.com/tks18/pfetl-household/commit/2c258273b2e9a94896b75187ca7c33195aab9b0e))


### Docs 📃

* **plan:** mark phase 032 complete ([34350e1](https://github.com/tks18/pfetl-household/commit/34350e17a54befac65d93daa3ae5f5b9719f54cf))

### [0.2.4](https://github.com/tks18/pfetl-household/compare/v0.2.3...v0.2.4) (2026-12-05)


### Features 🔥

* **ledger:** accept signed expenses and rebates ([91a427f](https://github.com/tks18/pfetl-household/commit/91a427f437c76d1bc39da56b7da8fee6bcfa2404))


### Tests 🧪

* **ledger:** verify rebate posting and signed totals ([726dca0](https://github.com/tks18/pfetl-household/commit/726dca0adeed9a36d6b296a4db74b8a63e94ce4d))


### Docs 📃

* **plan:** mark phase 031 complete ([fecacb2](https://github.com/tks18/pfetl-household/commit/fecacb22c286db42c1ac7a7a6f88eed709e3cc82))

### [0.2.3](https://github.com/tks18/pfetl-household/compare/v0.2.2...v0.2.3) (2026-12-05)


### Features 🔥

* **ledger:** post positive expenses through the shared ledger ([815ab76](https://github.com/tks18/pfetl-household/commit/815ab7653dc4675313fb54e464016ab164f27d83))


### Tests 🧪

* **ledger:** verify expense validation and SQLite posting ([5f5e4f8](https://github.com/tks18/pfetl-household/commit/5f5e4f8b7a76b6e76d798a74fbcb7fb6a1b7aa54))


### Docs 📃

* **plan:** mark phase 030 complete ([0dab709](https://github.com/tks18/pfetl-household/commit/0dab709339e25e581d1cfa4429c726da7f6dc10f))

### [0.2.2](https://github.com/tks18/pfetl-household/compare/v0.2.1...v0.2.2) (2026-12-05)


### Features 🔥

* **android:** add exact money parser and income entry state ([b12163a](https://github.com/tks18/pfetl-household/commit/b12163a7708748f52417ee3cdeae38fcd67c251f))
* **android:** implement income entry UI, route, and navigation ([7ae0f0d](https://github.com/tks18/pfetl-household/commit/7ae0f0d44b78171c1314e05c8f667c5be4b87783))


### Tests 🧪

* **android:** add income entry unit, UI, device, and golden tests ([627d82d](https://github.com/tks18/pfetl-household/commit/627d82dc69562a7a4d7a6093cb775a09fbfad4b8))


### Docs 📃

* **plan:** mark phase 029 complete ([155f5a8](https://github.com/tks18/pfetl-household/commit/155f5a80db7aab304c204938078723bbe2e48e3f))

### [0.2.1](https://github.com/tks18/pfetl-household/compare/v0.2.0...v0.2.1) (2026-12-05)


### Features 🔥

* **db:** wire canonical transaction CRUD and income write session ([2432ae3](https://github.com/tks18/pfetl-household/commit/2432ae3162a8a1aece1e9df1f70d3d10f7be05a9))
* **transactions:** add CreateIncomeUseCase and entry eligibility ([26f8b27](https://github.com/tks18/pfetl-household/commit/26f8b275a5ae3702a8c94deefaa8e6a8def72e42))


### Tests 🧪

* **transactions:** verify income persistence, rollbacks, and balances ([aba0806](https://github.com/tks18/pfetl-household/commit/aba080609283c86508b27a6121d200a79aa57002))


### Docs 📃

* **plan:** mark phase 028 complete ([b403951](https://github.com/tks18/pfetl-household/commit/b403951685c0ad5f4e33ef0ad8a2bee35f4e57aa))

## [0.2.0](https://github.com/tks18/pfetl-household/compare/v0.1.11...v0.2.0) (2026-12-05)


### Features 🔥

* **db:** reconcile transaction schema v12 and activate tag link ([c0b8f68](https://github.com/tks18/pfetl-household/commit/c0b8f68bd5fe757ea0b1377dc56fb6793cac8619))
* **transactions:** freeze canonical kinds, status, and sign policy ([f2eccaa](https://github.com/tks18/pfetl-household/commit/f2eccaa38825c5cf737e3f6c85a4a5b8cb2e32a8))


### Tests 🧪

* **transactions:** verify sign matrix, v12 migration, and balances ([5a84356](https://github.com/tks18/pfetl-household/commit/5a8435647764578aeb0fa7baf1342e526ff5d5af))


### Docs 📃

* **plan:** mark phase 027 complete ([f1ba982](https://github.com/tks18/pfetl-household/commit/f1ba9823f421005dfaede58eaa11802fdde7bbd5))

### [0.1.11](https://github.com/tks18/pfetl-household/compare/v0.1.10...v0.1.11) (2026-12-05)


### Features 🔥

* **tags:** add tag domain, repository ports, and use cases ([0b0d522](https://github.com/tks18/pfetl-household/commit/0b0d522ae979a2c9de2a9f84abaef7b01b719232))
* **tags:** persist tag table in schema v11 and wire app graphs ([33e7a31](https://github.com/tks18/pfetl-household/commit/33e7a3129dd9cc2d23992970a31448047d2bed94))


### Tests 🧪

* **tags:** verify domain, SQLite persistence, and graph guards ([176511c](https://github.com/tks18/pfetl-household/commit/176511c6e8959d2d41ad4038358f8d19f8c9918b))


### Docs 📃

* **plan:** mark phase 026 complete ([29e47d7](https://github.com/tks18/pfetl-household/commit/29e47d7b7d92fa77245c3377edd445f3267806a9))

### [0.1.10](https://github.com/tks18/pfetl-household/compare/v0.1.9...v0.1.10) (2026-12-04)


### Features 🔥

* **categories:** support expense trees in shared category use case ([9261e9d](https://github.com/tks18/pfetl-household/commit/9261e9dd71b81f132229ba94f4ec49fa57c7695e))


### Tests 🧪

* **categories:** verify expense hierarchy, isolation, and guards ([1266d78](https://github.com/tks18/pfetl-household/commit/1266d788ab82a139922f2ea6c77a9119c74ccacf))


### Docs 📃

* **plan:** mark phase 025 complete ([3b37953](https://github.com/tks18/pfetl-household/commit/3b37953197d90b8a4c5278ff13389c14219233db))

### [0.1.9](https://github.com/tks18/pfetl-household/compare/v0.1.8...v0.1.9) (2026-12-04)


### Features 🔥

* **categories:** add canonical category contracts ([8cef471](https://github.com/tks18/pfetl-household/commit/8cef471fdbfa34192f319976abb35c2de2561a54))
* **categories:** persist income category hierarchy ([56fce7f](https://github.com/tks18/pfetl-household/commit/56fce7f4b481b318664350754e41587dd0f27d5b))


### Tests 🧪

* **categories:** verify income tree, v10 migration, and guards ([7668b5b](https://github.com/tks18/pfetl-household/commit/7668b5ba4f71be4bfa2bf9df23b644eb8e499131))


### Docs 📃

* **plan:** mark phase 024 complete ([e75c13e](https://github.com/tks18/pfetl-household/commit/e75c13e689ce318a65d04a30c06c73cb9f037076))

### [0.1.8](https://github.com/tks18/pfetl-household/compare/v0.1.7...v0.1.8) (2026-12-04)


### Features 🔥

* **accounts:** derive canonical balances and liability positions ([c1e3e74](https://github.com/tks18/pfetl-household/commit/c1e3e745eac2e5dace3fd7a4c68c113aaa806a5f))
* **database:** add batch account balance queries and wiring ([cf0f8c0](https://github.com/tks18/pfetl-household/commit/cf0f8c0679938c21e43ef27f19ceabc4aaea8143))


### Tests 🧪

* **accounts:** verify balance engine, query plans, and overflow ([4d3b0bf](https://github.com/tks18/pfetl-household/commit/4d3b0bf44fe0aa8db7929e57f10017134c74e4db))


### Docs 📃

* **plan:** mark phase 023 complete ([7a44f34](https://github.com/tks18/pfetl-household/commit/7a44f340c44b8e374f99747ceafd11a9172c6882))

### [0.1.7](https://github.com/tks18/pfetl-household/compare/v0.1.6...v0.1.7) (2026-12-04)


### Features 🔥

* **database:** add transaction_record v9 schema and repository ([ee32c42](https://github.com/tks18/pfetl-household/commit/ee32c42d556ce8e6f351b2f90e7ef0a1b89dad51))
* **transactions:** persist canonical opening-balance ledger records ([43e7311](https://github.com/tks18/pfetl-household/commit/43e7311232961dbf37e49a4b04c3767943bd6762))


### Tests 🧪

* **transactions:** add opening balance and v9 migration tests ([105da83](https://github.com/tks18/pfetl-household/commit/105da83fa89829bc7ca06e309981de310ff116fc))


### Docs 📃

* **plan:** mark phase 022 complete ([5c4a0bf](https://github.com/tks18/pfetl-household/commit/5c4a0bffec69c3e584574aa800553e76b4aa05f6))

### [0.1.6](https://github.com/tks18/pfetl-household/compare/v0.1.5...v0.1.6) (2026-12-04)


### Features 🔥

* **accounts:** add independent lifecycle and presentation policies ([3d4a706](https://github.com/tks18/pfetl-household/commit/3d4a706cc6f924a855cee634d30aa2b8b79e30de))
* **database:** add account lifecycle and policy v8 migration ([38bad7e](https://github.com/tks18/pfetl-household/commit/38bad7e168c902fa06595e5f5d1278462d02c43a))


### Tests 🧪

* **accounts:** add policy independence and v8 migration tests ([859aeee](https://github.com/tks18/pfetl-household/commit/859aeee4cd6291d131cea50b15d97f4f47926812))


### Docs 📃

* **plan:** mark phase 021 complete ([b5d1cfa](https://github.com/tks18/pfetl-household/commit/b5d1cfab9c337cf48db0d955755e2ab70075ed18))

### [0.1.5](https://github.com/tks18/pfetl-household/compare/v0.1.4...v0.1.5) (2026-12-04)


### Features 🔥

* **accounts:** freeze classification, behavior, and sign semantics ([ecfd6aa](https://github.com/tks18/pfetl-household/commit/ecfd6aa16c8ac512bbe066ae7e7b7e081b9d1f0f))
* **database:** add account classification and behavior v7 schema ([3cdb583](https://github.com/tks18/pfetl-household/commit/3cdb583479f65c1decaaeb22702cfd915212af63))


### Tests 🧪

* **accounts:** add matrix, ledger sign, and migration tests ([953fad7](https://github.com/tks18/pfetl-household/commit/953fad7bd2e887b0df9e3b183ec35a1cfaf5b7f2))


### Docs 📃

* **plan:** document sign authority and mark phase 020 complete ([6457139](https://github.com/tks18/pfetl-household/commit/64571399046273be55df902aa248bede2b979c7b))

### [0.1.4](https://github.com/tks18/pfetl-household/compare/v0.1.3...v0.1.4) (2026-12-04)


### Features 🔥

* **accounts:** add base account domain and use cases ([819cde5](https://github.com/tks18/pfetl-household/commit/819cde531897e2cb265da6f662e923ab853048ff))
* **accounts:** wire account repositories and app graphs ([19aa7a6](https://github.com/tks18/pfetl-household/commit/19aa7a6a1eebee0d3ad955ceca6f4fe5bb6f4ae8))
* **database:** add account table schema and v6 migration ([5554337](https://github.com/tks18/pfetl-household/commit/55543377b13981d934b6cd54bd74e593f89f3803))


### Tests 🧪

* **accounts:** add account persistence, fk, and boundary tests ([3d489d3](https://github.com/tks18/pfetl-household/commit/3d489d3f221f3c403d5a5ef1a42246e19c405639))


### Docs 📃

* **plan:** mark phase 019 complete in roadmap ([6b167a0](https://github.com/tks18/pfetl-household/commit/6b167a005cedb4a07acbbf32ad15bebc38384e22))

### [0.1.3](https://github.com/tks18/pfetl-household/compare/v0.1.2...v0.1.3) (2026-12-04)


### Features 🔥

* **accounts:** add account group domain and use cases ([9cabfbc](https://github.com/tks18/pfetl-household/commit/9cabfbcbd8becc0dbd9810a68789e337a95646ec))
* **accounts:** wire account group repos and app graphs ([64a6f7d](https://github.com/tks18/pfetl-household/commit/64a6f7deb91a1ab07647c15a736343c3ab9c3a90))
* **database:** add account_group schema and v5 migration ([6bd76b9](https://github.com/tks18/pfetl-household/commit/6bd76b9408c4a93511a58682b50e4115cb9b435c))


### Tests 🧪

* **accounts:** add account group persistence and boundary tests ([90acf96](https://github.com/tks18/pfetl-household/commit/90acf96feebada846dd62248b9250303ac229351))


### Docs 📃

* **plan:** mark phase 018 complete in roadmap ([390074c](https://github.com/tks18/pfetl-household/commit/390074c4f556c23c4bb1ef640b27317fb5fb1b16))

### [0.1.2](https://github.com/tks18/pfetl-household/compare/v0.1.1...v0.1.2) (2026-12-04)


### Features 🔥

* **currency:** add exact fx arithmetic, facts, and converter ([fae7927](https://github.com/tks18/pfetl-household/commit/fae792794600865d09fd2e1a1b3e470d6bcf8c3b))
* **currency:** wire sqldelight exchange-rate repos and graphs ([0e5be3e](https://github.com/tks18/pfetl-household/commit/0e5be3e70c782c0f83ca430c5564f428261850af))
* **database:** add exchange rate schema and v4 migration ([12db5e6](https://github.com/tks18/pfetl-household/commit/12db5e66e9e7b9faeea3d48b7787f25e41957952))


### Tests 🧪

* **currency:** add fx domain, persistence, and boundary tests ([f728471](https://github.com/tks18/pfetl-household/commit/f72847113d97685e58e11836164d85cafadc02a5))


### Docs 📃

* **plan:** mark phase 017 complete in roadmap ([6bc716a](https://github.com/tks18/pfetl-household/commit/6bc716a00f9d9d020b6065340e1225610d1da03e))

### [0.1.1](https://github.com/tks18/pfetl-household/compare/v0.1.0...v0.1.1) (2026-12-04)


### Features 🔥

* **currency:** add currency domain and exact money formatting ([84a639a](https://github.com/tks18/pfetl-household/commit/84a639a2c9c4317ab8e0c437a8a1d63913703c12))
* **currency:** wire sqldelight currency repositories and graphs ([91bba27](https://github.com/tks18/pfetl-household/commit/91bba271c3baae8a4426bc30c643e678399a0b3d))
* **database:** add currency schema and v3 household migration ([ed33565](https://github.com/tks18/pfetl-household/commit/ed33565d97eda9a1904e3b0a3558149f07d24742))


### Tests 🧪

* **currency:** add domain, persistence, migration, and boundary tests ([b99ee03](https://github.com/tks18/pfetl-household/commit/b99ee038407740862ce97e4b70459a2f59861b14))


### Docs 📃

* **plan:** mark phase 016 complete in roadmap ([5f7a235](https://github.com/tks18/pfetl-household/commit/5f7a235266e90f3684a202e7b5aa7b6ef749d9ed))

## [0.1.0](https://github.com/tks18/pfetl-household/compare/v0.1.0-dev.15...v0.1.0) (2026-12-04)


### Build System 🏗

* **database:** configure two sqldelight databases and verify gates ([55f055a](https://github.com/tks18/pfetl-household/commit/55f055a63f1af4d5ed7784b9f89e7b49bebcce4f))


### Features 🔥

* **database:** add household and evidence schemas with migrations ([a877301](https://github.com/tks18/pfetl-household/commit/a8773018cda0e2f46abcc7de9ca22ce73ab0cca6))
* **database:** wire two-db driver factories into app graphs ([b275796](https://github.com/tks18/pfetl-household/commit/b27579672c9d3616676b07037029d3860ba842fc))


### Tests 🧪

* **database:** add jvm, android, and boundary platform gate tests ([413fd33](https://github.com/tks18/pfetl-household/commit/413fd33efb60bcd6c450ca2afdbc3edb150694bb))


### Docs 📃

* **plan:** complete phase 015 m0 gate and add root-detection plan ([98d5801](https://github.com/tks18/pfetl-household/commit/98d5801801e3ae7c4d0e09252736a0c175951c77))

## [0.1.0-dev.15](https://github.com/tks18/pfetl-household/compare/v0.1.0-dev.14...v0.1.0-dev.15) (2026-12-04)


### Build System 🏗

* **desktop:** add compose material icons and ui test dependencies ([f64f31b](https://github.com/tks18/pfetl-household/commit/f64f31b4d42e74b478f11bb60193b040dbff063c))


### Features 🔥

* **desktop:** add desktop theme tokens and workspace destinations ([5f901af](https://github.com/tks18/pfetl-household/commit/5f901affe98a1f33293d0fb122614c03cb2778fc))
* **desktop:** establish household companion shell ([12b747b](https://github.com/tks18/pfetl-household/commit/12b747b533d14e4556cb9fcd6a8f6af522b59e7a))


### Tests 🧪

* **desktop:** add shell interaction, keyboard, and layout tests ([2b3b4eb](https://github.com/tks18/pfetl-household/commit/2b3b4ebe1df7abf59481eaa231152ad654afe0d3))


### Docs 📃

* **plan:** mark phase 014 desktop companion baseline complete ([2312bf5](https://github.com/tks18/pfetl-household/commit/2312bf58b82bf2b488fa83278e7cbc86684be3e0))

## [0.1.0-dev.14](https://github.com/tks18/pfetl-household/compare/v0.1.0-dev.13...v0.1.0-dev.14) (2026-12-04)


### Build System 🏗

* **android:** configure baseline profile plugin and benchmark gates ([68bfc61](https://github.com/tks18/pfetl-household/commit/68bfc61f1adb03a6a782ff6cf36d9a2ab33701d3))


### Performance Improvements 🏎

* **android:** add benchmark landmarks and startup baseline profile ([95fbe7e](https://github.com/tks18/pfetl-household/commit/95fbe7eb27d2ffffc4c01356bf522af6efa90eef))


### Tests 🧪

* **benchmark:** add startup macrobenchmarks and profile generator ([c2f9278](https://github.com/tks18/pfetl-household/commit/c2f927884d88e89ed9df08d583d9ff6071a835ff))


### Docs 📃

* document performance tasks and mark phase 013 complete ([8d68ece](https://github.com/tks18/pfetl-household/commit/8d68ece1c36f68afe9d7b1220e8855a72c691e63))
* **plan:** document R8, signing, and DB security checkpoints ([a7cd9f5](https://github.com/tks18/pfetl-household/commit/a7cd9f5fe2d01d74be31e9895a890c5c491f374e))

## [0.1.0-dev.13](https://github.com/tks18/pfetl-household/compare/v0.1.0-dev.12...v0.1.0-dev.13) (2026-12-03)


### Build System 🏗

* **android:** configure screenshot test suite and verifyVisual ([d0529c8](https://github.com/tks18/pfetl-household/commit/d0529c8c440ee43e62fdab09d07333745d0098a3))


### Tests 🧪

* **android:** add synthetic preview fixtures and foundation goldens ([577f2a9](https://github.com/tks18/pfetl-household/commit/577f2a93932e026c2c55d4c8f4ba5d05253a5a4a))


### Docs 📃

* **plan:** mark Phase 012 complete in roadmap tracker ([312ba63](https://github.com/tks18/pfetl-household/commit/312ba63fbf576377333b2dfc10e1e43d213af7c2))

## [0.1.0-dev.12](https://github.com/tks18/pfetl-household/compare/v0.1.0-dev.11...v0.1.0-dev.12) (2026-12-03)


### Features 🔥

* **android:** add accessibility helpers and reduced-motion contract ([30419a8](https://github.com/tks18/pfetl-household/commit/30419a86d0d4d0cc5c1e650c8a63112a0c3c0ab3))


### Bug Fixes 🛠

* **android:** audit shell, surfaces, and forms for accessibility ([68131b4](https://github.com/tks18/pfetl-household/commit/68131b432f7e9739b6bf09786b1780faccbb9628))


### Tests 🧪

* **android:** add accessibility, 48dp target, and 200% font tests ([a675c91](https://github.com/tks18/pfetl-household/commit/a675c917efdc4b41dd034f7aea736462a273ec80))


### Docs 📃

* **plan:** mark Phase 011 complete in roadmap tracker ([f860e5c](https://github.com/tks18/pfetl-household/commit/f860e5c30170ac4c71ff2e761f4c7eb2c857c794))

## [0.1.0-dev.11](https://github.com/tks18/pfetl-household/compare/v0.1.0-dev.10...v0.1.0-dev.11) (2026-12-03)


### Features 🔥

* **android:** add form validation, text, money, and selector fields ([1541804](https://github.com/tks18/pfetl-household/commit/154180410919ed217d38c43e10e6e051931a9ce0))
* **android:** add HouseholdSelectionSheet modal bottom-sheet wrapper ([9600a7c](https://github.com/tks18/pfetl-household/commit/9600a7c1df2e6eb340f5cd27d659f5e97ec15c86))


### Tests 🧪

* **android:** add form harness, previews, and IME/validation tests ([9d3658b](https://github.com/tks18/pfetl-household/commit/9d3658b9ee08d73d63ddc8a821234b9bb96c0747))


### Docs 📃

* **plan:** mark Phase 010 complete in roadmap tracker ([11c2988](https://github.com/tks18/pfetl-household/commit/11c298833ecd0ad9df2a0c15c5a8066052cc0de1))

## [0.1.0-dev.10](https://github.com/tks18/pfetl-household/compare/v0.1.0-dev.9...v0.1.0-dev.10) (2026-12-03)


### Features 🔥

* **android:** add HouseholdScreen, section header, metric, and row ([9be9a55](https://github.com/tks18/pfetl-household/commit/9be9a55640e25e226b9bcde97293a5448b1241c4))
* **android:** add Loading, Empty, Error, and Unavailable states ([2b48c68](https://github.com/tks18/pfetl-household/commit/2b48c68eeb43a22585cb4bbd88fcfe275188d1c4))


### Code Refactoring 🖌

* **android:** adopt Household components in placeholder screens ([aa2e074](https://github.com/tks18/pfetl-household/commit/aa2e074598c599ef9575d34c3fa13b6bb29c484f))


### Tests 🧪

* **android:** add component previews and surface-state semantics tests ([ad3d2fd](https://github.com/tks18/pfetl-household/commit/ad3d2fd71b98084482795067aa6f719cea4966dd))


### Docs 📃

* **plan:** mark Phase 009 complete in roadmap tracker ([9019cd1](https://github.com/tks18/pfetl-household/commit/9019cd138711de83485caaabe97246543f0ed5f9))

## [0.1.0-dev.9](https://github.com/tks18/pfetl-household/compare/v0.1.0-dev.8...v0.1.0-dev.9) (2026-12-03)


### Features 🔥

* **android:** adapt shell chrome and NavDisplay for compact and wide ([3373cbd](https://github.com/tks18/pfetl-household/commit/3373cbd1673395500977003ab7265a88c25b35bb))
* **android:** add adaptive window layout and edge-to-edge setup ([4f76d28](https://github.com/tks18/pfetl-household/commit/4f76d28d793475135fb373c6f85ced5a7687a8df))


### Tests 🧪

* **android:** add adaptive layout, resize, and back-contract tests ([a23d95a](https://github.com/tks18/pfetl-household/commit/a23d95a57b3bfc7e75e576c626f9a652985dab34))


### Docs 📃

* **plan:** mark Phase 008 complete in roadmap tracker ([f560301](https://github.com/tks18/pfetl-household/commit/f560301bc25471d51502f40d94e0a24d1a600fa3))

## [0.1.0-dev.8](https://github.com/tks18/pfetl-household/compare/v0.1.0-dev.7...v0.1.0-dev.8) (2026-12-03)


### Features 🔥

* **android:** wire haptics into theme, settings copy, and previews ([01f1150](https://github.com/tks18/pfetl-household/commit/01f11505638410e0833b61d8b027711f090f546d))
* **design:** add semantic HapticIntent and HouseholdHaptics ([3f237e1](https://github.com/tks18/pfetl-household/commit/3f237e1284dff0311da235a540db60f54d7ecf79))


### Tests 🧪

* **android:** add semantic haptics, boundary, and shell tests ([e14e834](https://github.com/tks18/pfetl-household/commit/e14e83470c336ea84360aab372d3898930209746))


### Docs 📃

* **plan:** mark Phase 007 complete in roadmap tracker ([850c03d](https://github.com/tks18/pfetl-household/commit/850c03dbb6f07e0f369792d10a148e490e80625d))

## [0.1.0-dev.7](https://github.com/tks18/pfetl-household/compare/v0.1.0-dev.6...v0.1.0-dev.7) (2026-12-03)


### Features 🔥

* **android:** wire motion scheme into theme, nav, and previews ([3a92f0a](https://github.com/tks18/pfetl-household/commit/3a92f0ae5a50168d6e66fb8d881bb4ee3712383e))
* **design:** define HouseholdMotionScheme and reduced-motion policy ([ac8f354](https://github.com/tks18/pfetl-household/commit/ac8f354bb7a5165b670d78eea9d6b72b73f3e204))


### Tests 🧪

* **android:** add motion scheme, boundary, and rapid-nav tests ([890f42e](https://github.com/tks18/pfetl-household/commit/890f42e711b00491cff57f754d53a99ad25e9a14))


### Docs 📃

* **plan:** mark Phase 006 complete in roadmap tracker ([fa46337](https://github.com/tks18/pfetl-household/commit/fa46337df2e339620aa8a8403f3a6564e4c53f85))

## [0.1.0-dev.6](https://github.com/tks18/pfetl-household/compare/v0.1.0-dev.5...v0.1.0-dev.6) (2026-12-03)


### Features 🔥

* **android:** apply design tokens to theme, shell, and previews ([0428ba2](https://github.com/tks18/pfetl-household/commit/0428ba2917e5cb2288bbb984e2d6dcec86a7515e))
* **design:** add financial number presentation formatters ([8c3abd7](https://github.com/tks18/pfetl-household/commit/8c3abd71eef9e78fa8c0983f558f6c47a8b01d16))
* **design:** add typography, spacing, and dimension tokens ([d351799](https://github.com/tks18/pfetl-household/commit/d351799863b613216c75f49c439f4a0a42cdfc6c))


### Tests 🧪

* **android:** add formatter, contrast, and font-scale tests ([f86d775](https://github.com/tks18/pfetl-household/commit/f86d775c291ad1d5b6ac67d8a394f52ca61953c5))


### Docs 📃

* add auth plan 10 batches ([070e9f2](https://github.com/tks18/pfetl-household/commit/070e9f26eebc873c3aa57b5aeef25c5b89c955e0))
* add auth plan 11-13 batches ([f8af08e](https://github.com/tks18/pfetl-household/commit/f8af08e58a96997fd4c0fd8bb5246e304bdf160a))
* add auth plan 13-15 batches ([546178f](https://github.com/tks18/pfetl-household/commit/546178f3ac366250c4ade4e8ea65fd2f7176b590))
* add auth plan 16 batch ([25e6e27](https://github.com/tks18/pfetl-household/commit/25e6e27cb50569ca24874b1c433f2160d588e491))
* add auth plan 17 batch ([267da64](https://github.com/tks18/pfetl-household/commit/267da646ff2358c33dfcb361eaf22147496ad44b))
* add auth plan 18 batch ([c710408](https://github.com/tks18/pfetl-household/commit/c71040872f232eabbc0bfaaf600f682c748bca9a))
* add auth plan 19 batch ([6786d63](https://github.com/tks18/pfetl-household/commit/6786d63205f2501bba1b773dc75c34d7aff63f97))
* add auth plan 20 batch ([6fedad1](https://github.com/tks18/pfetl-household/commit/6fedad1599fad186764d45866c0c92b14c55a554))
* add auth plan 21 batch ([36fa32a](https://github.com/tks18/pfetl-household/commit/36fa32acac210fe87f54bf4107199d4caaded356))
* add auth plan 22 final batch ([c3b2858](https://github.com/tks18/pfetl-household/commit/c3b28584972111fb5cb9ddc251bc0e6d2e35c0d1))
* **plan:** mark Phase 005 complete in roadmap tracker ([b0c5f2e](https://github.com/tks18/pfetl-household/commit/b0c5f2ed75a0b11e62bedaceadf9a76a5800110e))

## [0.1.0-dev.5](https://github.com/tks18/pfetl-household/compare/v0.1.0-dev.4...v0.1.0-dev.5) (2026-12-03)


### Build System 🏗

* **deps:** pin Navigation 3, icons, and Compose test artifacts ([1801c02](https://github.com/tks18/pfetl-household/commit/1801c02936bba979df4f5d60f6058f6e5f318b24))


### Features 🔥

* **android:** add HouseholdTheme color, shape, and finance roles ([3910c58](https://github.com/tks18/pfetl-household/commit/3910c58b16434ac00000b18359195d4145e29885))
* **android:** add Navigation 3 shell and placeholder screens ([7dc7a32](https://github.com/tks18/pfetl-household/commit/7dc7a32ddac3ed68834c2d60f1d481998c1e1bfc))


### Tests 🧪

* **android:** add shell previews and navigation UI tests ([9bb5412](https://github.com/tks18/pfetl-household/commit/9bb5412867c56dcf26468204a59ac98643746323))


### Docs 📃

* **plan:** mark Phase 004 complete in roadmap tracker ([99fad26](https://github.com/tks18/pfetl-household/commit/99fad2636776f221730578c5206850896eb19f7a))

## [0.1.0-dev.4](https://github.com/tks18/pfetl-household/compare/v0.1.0-dev.3...v0.1.0-dev.4) (2026-12-03)


### Features 🔥

* **foundation:** add CurrencyCode, MoneyAmount, and ExactRate contracts ([23dcf4c](https://github.com/tks18/pfetl-household/commit/23dcf4c4d7b847c828518f5627dde495218310dc))


### Code Refactoring 🖌

* **architecture:** enforce explicit DI and metadata seams ([6e1f014](https://github.com/tks18/pfetl-household/commit/6e1f014dc76639389a0730ad9814907bba252b74))
* **foundation:** generalize ID, dispatcher, and error contracts ([7ecf384](https://github.com/tks18/pfetl-household/commit/7ecf38438eec811b686aeb14a5ba727662de9ef2))


### Tests 🧪

* **foundation:** cover money, rate, ID, and boundary guard fixtures ([92321b0](https://github.com/tks18/pfetl-household/commit/92321b06bfb740fe4d125192b20edd4f6ac72e1e))


### Docs 📃

* add batch 7 plan files ([d932765](https://github.com/tks18/pfetl-household/commit/d932765ec33a6b913c13c001c8893a546a74b447))
* add proper plan now ([6392770](https://github.com/tks18/pfetl-household/commit/6392770be44bade165d5b6e0ca50f2233987dd7e))
* add proper plan now ([767bc5a](https://github.com/tks18/pfetl-household/commit/767bc5a16b7b14426a949b854fdacc886cc11ae1))
* **plan:** mark Phases 001 to 003 complete in roadmap tracker ([7f4cfdd](https://github.com/tks18/pfetl-household/commit/7f4cfdd6fda93980cec114ce9cc24cd80dd93c27))
* remove stale plan ([5833c53](https://github.com/tks18/pfetl-household/commit/5833c53969fab0bab2cbeac9d8ef54ac73c54bb4))

## [0.1.0-dev.3](https://github.com/tks18/pfetl-household/compare/v0.1.0-dev.2...v0.1.0-dev.3) (2026-12-02)


### Features 🔥

* **android:** wire manual AndroidAppGraph composition root ([74c2e3e](https://github.com/tks18/pfetl-household/commit/74c2e3ef451b5e9bf3a8aafd245295fcd3bda634))
* **desktop:** wire read-only DesktopAppGraph composition root ([7a05ba7](https://github.com/tks18/pfetl-household/commit/7a05ba7feadf8b1f7921bc54cd624a2e2bc68ffd))
* **shared:** add AppDispatchers and privacy-safe AppLogger contracts ([fb1ea1d](https://github.com/tks18/pfetl-household/commit/fb1ea1d5afe7442763fb4538526670022ed1a351))


### Tests 🧪

* **architecture:** enforce dependency boundaries and DI smoke tests ([d4b6a95](https://github.com/tks18/pfetl-household/commit/d4b6a95dcebc605b631b1fadb72780dc27e7f1cc))


### CI 🛠

* **scripts:** fix release target tagging and PR diagnostics ([b37a5aa](https://github.com/tks18/pfetl-household/commit/b37a5aa9303fa3cc1ef07073b1e761675793e6b0))


### Docs 📃

* **plan:** mark Phase 003 complete in roadmap tracker ([09287d5](https://github.com/tks18/pfetl-household/commit/09287d5ab58c332bb753240f2ea94d0445b3d83c))

## [0.1.0-dev.2](https://github.com/tks18/pfetl-household/compare/v0.1.0-dev.1...v0.1.0-dev.2) (2026-12-02)


### Others 🔧

* **repo:** exclude scripts directory from GitHub language stats ([fc38eaa](https://github.com/tks18/pfetl-household/commit/fc38eaa3b905c269974d1808adb3592657dfc2ab))


### CI 🛠

* **scripts:** publish releases directly and make updates idempotent ([56d73b5](https://github.com/tks18/pfetl-household/commit/56d73b5adf2ed15443ee80dc92d741c593852a55))

## [0.1.0-dev.1](https://github.com/tks18/pfetl-household/compare/v0.1.0-dev.0...v0.1.0-dev.1) (2026-12-02)


### CI 🛠

* **tasks:** enable automatic PR creation for prereleases ([e2f28d8](https://github.com/tks18/pfetl-household/commit/e2f28d8245084e23511da6977013edc470169a7a))


### Features 🔥

* **foundation:** add AppResult, HouseholdId, and HouseholdClock types ([fa657db](https://github.com/tks18/pfetl-household/commit/fa657db8221107ee9c815b15f8484784313f02df))
* **platform:** add Android and JVM IdGenerator and clock adapters ([5895e09](https://github.com/tks18/pfetl-household/commit/5895e0924b56d67ecdd9dbcc10cb33688eae9eac))


### Tests 🧪

* **foundation:** cover typed IDs, clock doubles, and AppResult errors ([d187ca9](https://github.com/tks18/pfetl-household/commit/d187ca95562d147eff1110e57c92b36aa400f4dc))


### Others 🔧

* **scripts:** add lint, test, dev, and app run scripts to yarn ([369f8f2](https://github.com/tks18/pfetl-household/commit/369f8f244b05960607c4733e3eeb00099e12b7de))


### Docs 📃

* **plan:** mark Phase 002 complete in roadmap tracker ([58bf4d6](https://github.com/tks18/pfetl-household/commit/58bf4d6c702a8674f303eb7dd90f0db7f14be3c4))

## 0.1.0-dev.0 (2026-12-02)


### Build System 🏗

* **gradle:** bootstrap wrapper, version catalog, and verify tasks ([b4b46ea](https://github.com/tks18/pfetl-household/commit/b4b46ea4a88b1c0f190bcae9ef26e42ee41012ee))


### Tests 🧪

* **shared:** add common, android, and jvm bootstrap contract tests ([cc1670c](https://github.com/tks18/pfetl-household/commit/cc1670c6f2d3b34a6b714958a639b07503fe42b0))


### Features 🔥

* **android:** bootstrap Material 3 launch activity and app icons ([0dd6cab](https://github.com/tks18/pfetl-household/commit/0dd6cab91d585ac0853652aa30b3a4b31a35346f))
* **desktop:** add read-only Compose desktop entry point and icons ([704e5e3](https://github.com/tks18/pfetl-household/commit/704e5e31a09101903e90f6e5a5518925c60dd930))
* **shared:** add UI-free KMP platform contracts and bootstrap metadata ([b172746](https://github.com/tks18/pfetl-household/commit/b1727460e7cd73fad59ace81b78668dd03271602))


### Performance Improvements 🏎

* **benchmark:** scaffold macrobenchmark startup harness module ([b66bbe8](https://github.com/tks18/pfetl-household/commit/b66bbe8a3f8b9bc52a7a3f799e8434a37e54960b))


### Docs 📃

* add comprehensive project plan ([c8d6ba5](https://github.com/tks18/pfetl-household/commit/c8d6ba56ac1f8b8c00e1cce2c17eb347e76b8d71))
* add project plan readme ([4cff922](https://github.com/tks18/pfetl-household/commit/4cff922de2fcd61ff8167addfd169edf74c5f9ed))
* **repo:** document Windows setup and mark Phase 001 complete ([df38b15](https://github.com/tks18/pfetl-household/commit/df38b158ca43e9a841007c311782d1fbf522d009))


### Others 🔧

* **release:** add gradle version bumper and prerelease workflow ([2e48847](https://github.com/tks18/pfetl-household/commit/2e48847b0d2858e5907a4987d651687eb1142595))
* **release:** configure package.json, versionrc, and commit overrides ([24db2e3](https://github.com/tks18/pfetl-household/commit/24db2e330b57bd549ad06f0a1e5c5c52665ab5f3))
* **repo:** add gitignore, license, and yarn config ([a0a3d0b](https://github.com/tks18/pfetl-household/commit/a0a3d0b6ddde79db95745c043be03cc9cc029cda))
* **repo:** stop tracking .commit_overrides.json ([1462de0](https://github.com/tks18/pfetl-household/commit/1462de0da12193c64203361926a77e4e08a68827))
* **repo:** update gitignore, editorconfig, and brand logo asset ([4bfd7b1](https://github.com/tks18/pfetl-household/commit/4bfd7b1229810ac2e8f4cc60814f16661c6d1773))


### CI 🛠

* **scripts:** add commit, PR, and release automation scripts ([f1bf740](https://github.com/tks18/pfetl-household/commit/f1bf740913f60fb9a5e01f148c77f8e10dffea76))
* **scripts:** update release, PR, and commit scripts for KMP prereleases ([3987440](https://github.com/tks18/pfetl-household/commit/39874409098967478263f64004f36318609ef91c))
