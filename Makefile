# Anis. Run `make` to see every command.
.DEFAULT_GOAL := help
MAKEFLAGS += --no-print-directory

GRADLE := docker compose run --rm android ./gradlew
SWIFT_FILES := ios/Anis ios/AnisUITests ios/AnisCore/Sources ios/AnisCore/Tests ios/AnisCore/Package.swift

.PHONY: help setup doctor dev ios iphone xcode android android-light android-screens android-shell \
        test test-shared test-ios test-ios-screens test-android check format lint lint-android lint-ios quran voice voice-check design fixtures drawing png clean reset hooks voice-measure adhan

help: ## Show this help
	@awk 'BEGIN {FS = ":.*## "} /^##@/ {printf "\n%s\n", substr($$0, 5)} /^[a-z-]+:.*## / {printf "  make %-16s %s\n", $$1, $$2}' $(MAKEFILE_LIST)

##@ Start
setup: doctor quran voice adhan hooks ## Prepare this computer: check tools, fetch the Quran source, the speech model and the adhan
	@docker compose pull --quiet android
	@echo "Ready. Next: make dev"

doctor: ## Check the installed tools
	@scripts/doctor.sh

hooks: ## Stop a commit that holds a recording
	@scripts/install_hook.sh

dev: quran voice adhan design fixtures ## Build both apps and open the iPhone app in the Simulator
	@$(MAKE) -j2 ios android

##@ iPhone
ios: quran voice adhan ## Build and open the app in the iOS Simulator
	@scripts/ios.sh simulator

iphone: quran voice adhan ## Build and install the app on a connected iPhone
	@scripts/ios.sh device

xcode: quran voice adhan ## Open the project in Xcode
	@open ios/Anis.xcodeproj

##@ Android, in Docker
android: quran voice adhan ## Build the debug APK
	@$(GRADLE) :app:assembleDebug
	@echo "APK: android/app/build/outputs/apk/debug/app-debug.apk"

android-light: quran voice adhan ## Build a small APK to send to a phone (64-bit phones only)
	@$(GRADLE) :app:assembleLight
	@echo "APK: android/app/build/outputs/apk/light/app-light.apk"

android-screens: quran voice adhan ## Draw every screen to android/app/src/test/screenshots
	@$(GRADLE) :app:recordRoborazziDebug --tests '*ScreenshotTest' --tests '*FoldTest' --tests '*LargeTextTest'

android-shell: ## Open a shell in the Android container
	@docker compose run --rm android bash

##@ Quality
test: ## Run every test, in parallel
	@$(MAKE) -j3 test-shared test-ios test-android

test-shared: ## SQL and planner reference tests
	@python3 -m unittest discover -s shared/tests

test-ios: quran ## Swift tests, on the Mac
	@swift test --quiet --package-path ios/AnisCore

test-ios-screens: quran voice adhan ## Use the iPhone app like a person, in a Simulator. Takes minutes
	@scripts/ios.sh test

test-android: quran voice adhan ## Java tests, in Docker
	@$(GRADLE) :app:testDebugUnitTest

check: ## Fail when a generated file is stale, the two apps use different words or a recording is in git
	@python3 scripts/check_recordings.py
	@python3 scripts/build_design.py --check
	@python3 scripts/build_fixtures.py --check
	@python3 scripts/check_wording.py

lint: lint-ios lint-android ## Android Lint, Java format and Swift format

lint-android:
	@$(GRADLE) :app:lintDebug spotlessCheck

lint-ios:
	@swift format lint --strict --recursive $(SWIFT_FILES)

format: ## Format Java and Swift
	@$(GRADLE) spotlessApply
	@swift format --in-place --recursive $(SWIFT_FILES)

##@ Shared files
quran: ## Download, verify and build the Quran database
	@python3 scripts/build_quran.py

voice: ## Download and verify the speech model and library
	@python3 scripts/fetch_voice.py

adhan: ## Download, check and prepare the recordings of the adhan
	@python3 scripts/build_adhan.py

voice-check: quran voice ## Follow a recording: make voice-check SOUND=file FIRST=3701 LAST=3783
	@ffmpeg -v error -i "$(SOUND)" -ac 1 -ar 16000 -f f32le - | \
		swift run --quiet -c release --package-path ios/AnisCore voice-check shared $(FIRST) $(LAST)

voice-measure: quran voice ## Replay marked recordings and compare: make voice-measure DIR=folder, see docs/voice/measuring.md
	@swift build --quiet -c release --package-path ios/AnisCore --product voice-check
	@python3 scripts/replay_recordings.py "$(DIR)"
	@python3 scripts/measure_voice.py "$(DIR)"

design: ## Turn tokens and SVG files into app resources
	@python3 scripts/build_design.py

fixtures: ## Rewrite the shared test cases from the reference code
	@python3 scripts/build_fixtures.py

drawing: ## Rewrite how each verse must be drawn. Needs `brew install harfbuzz`
	@python3 scripts/build_drawing.py

png: ## Redraw the icon and banner images after changing a brand SVG
	@scripts/render_png.sh
	@$(MAKE) design

##@ Clean
clean: ## Delete build results. Keeps downloads
	rm -rf ios/build ios/AnisCore/.build android/build android/app/build android/.gradle shared/build
	find scripts shared -name __pycache__ -type d -prune -exec rm -rf {} +

reset: clean ## Also delete the Quran source and the Docker caches of this project
	rm -rf shared/quran/sources
	docker compose down --volumes
