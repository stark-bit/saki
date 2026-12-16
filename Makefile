# External: adb needs Developer options > USB debugging on, and the phone's "Allow USB debugging?" prompt accepted

SDK_DIR  := $(shell grep sdk.dir local.properties 2>/dev/null | cut -d'=' -f2)
ADB      := $(or $(shell which adb 2>/dev/null),$(SDK_DIR)/platform-tools/adb)
GRADLEW  := ./gradlew
APK      := app/build/outputs/apk/debug/app-debug.apk
TEST_APK := app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
PACKAGE  := dev.starkbit.saki
DEBUG_PACKAGE := $(PACKAGE).debug
AVD_NAME := saki-check
AVD_IMAGE := system-images;android-35;google_apis;x86_64
EMULATOR := emulator-5554
SDK_BIN  := $(SDK_DIR)/cmdline-tools/latest/bin
export ANDROID_AVD_HOME ?= $(HOME)/.config/.android/avd

# External: adb lists ready phones as "device", others as "offline" or "unauthorized"
DEVICE ?= $(shell $(ADB) devices 2>/dev/null | grep -v 'List' | grep 'device$$' | head -1 | awk '{print $$1}')

GREEN  := \033[0;32m
YELLOW := \033[0;33m
RED    := \033[0;31m
CYAN   := \033[0;36m
NC     := \033[0m

.DEFAULT_GOAL := help

.PHONY: help device emulator emulator-stop build install uninstall clean run test format check device-check push-parakeet bench release

help: ## Show this help message
	@echo "$(CYAN)Saki Makefile$(NC)"
	@echo ""
	@grep -E '^[a-zA-Z_-]+:.*?## .*$$' $(MAKEFILE_LIST) | \
		sort | \
		awk 'BEGIN {FS = ":.*?## "}; \
			{printf "  $(GREEN)%-14s$(NC) %s\n", $$1, $$2}'
	@echo ""
	@echo "Current DEVICE: $(or $(DEVICE),$(YELLOW)none detected$(NC))"

device: ## List connected devices + serial numbers
	@echo "$(CYAN)Connected devices:$(NC)"
	@$(ADB) devices
	@echo ""
	@if [ -z "$(DEVICE)" ]; then \
		echo "$(YELLOW)No device detected. Is USB debugging enabled? Phone unlocked?$(NC)"; \
		echo "Try: adb kill-server && make device"; \
	else \
		echo "$(GREEN)Using DEVICE: $(DEVICE)$(NC)"; \
	fi

build: ## Build debug APK (assembleDebug)
	@echo "$(CYAN)Building debug APK...$(NC)"
	$(GRADLEW) assembleDebug
	@echo "$(GREEN)Built: $(APK)$(NC)"

install: ## Install debug APK on device
ifeq ($(DEVICE),)
	$(error $(RED)No device found. Run 'make device' first.$(NC))
endif
	@echo "$(CYAN)Installing to $(DEVICE)...$(NC)"
	$(ADB) -s $(DEVICE) install -r $(APK)
	@echo "$(GREEN)Installed.$(NC)"

uninstall: ## Remove the debug app from device
ifeq ($(DEVICE),)
	$(error $(RED)No device found. Run 'make device' first.$(NC))
endif
	@echo "$(CYAN)Uninstalling from $(DEVICE)...$(NC)"
	$(ADB) -s $(DEVICE) uninstall $(DEBUG_PACKAGE)
	@echo "$(GREEN)Uninstalled.$(NC)"

run: build install ## Build and install (full pipeline)

VERSION := $(shell grep -m1 versionName app/build.gradle | sed -E 's/.*"(.*)".*/\1/')

release: ## Build signed release APK (arm64) into dist/, and record the names Android stores in config/released-components.txt
	$(GRADLEW) assembleRelease
	mkdir -p dist
	cp app/build/outputs/apk/release/app-release.apk dist/saki-$(VERSION).apk
	$(GRADLEW) testDebugUnitTest --tests dev.starkbit.saki.ComponentsTest.listsStoredNamesForTheNextRelease --rerun
	cp app/build/released-components.txt config/released-components.txt
	@echo "$(GREEN)dist/saki-$(VERSION).apk$(NC)"

clean: ## Remove build artifacts
	@echo "$(CYAN)Cleaning...$(NC)"
	$(GRADLEW) clean
	@echo "$(GREEN)Clean.$(NC)"

test: ## Run unit tests (JVM, no device needed)
	$(GRADLEW) testDebugUnitTest

format: ## Reformat Java code (make check fails on unformatted code)
	$(GRADLEW) spotlessApply

check: ## Formatting, package boundaries, comments, complexity, copy-paste, lint and unit tests, fastest first (no device needed)
	$(GRADLEW) spotlessCheck checkstyle
	$(GRADLEW) pmd cpd
	$(GRADLEW) lintDebug
	$(GRADLEW) testDebugUnitTest

emulator: ## Boot a headless Android emulator that device-check can drive instead of the phone (installs it on first run)
	@test -d "$(ANDROID_AVD_HOME)/$(AVD_NAME).avd" || { \
		yes | $(SDK_BIN)/sdkmanager --licenses >/dev/null; \
		$(SDK_BIN)/sdkmanager "emulator" "$(AVD_IMAGE)" && \
		echo no | $(SDK_BIN)/avdmanager create avd -n $(AVD_NAME) -k "$(AVD_IMAGE)" -d pixel_7; }
	@$(ADB) -s $(EMULATOR) get-state >/dev/null 2>&1 || { \
		nohup $(SDK_DIR)/emulator/emulator -avd $(AVD_NAME) -port 5554 -no-window -no-audio -no-boot-anim \
			-no-snapshot-save -gpu swiftshader_indirect >/tmp/saki-emulator.log 2>&1 & }
	@echo "$(CYAN)Waiting for $(EMULATOR) to boot...$(NC)"
	@for i in $$(seq 90); do \
		[ "$$($(ADB) -s $(EMULATOR) shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && exit 0; \
		sleep 2; \
	done; echo "$(RED)$(EMULATOR) did not boot in 3 minutes. See /tmp/saki-emulator.log$(NC)"; exit 1
	@echo "$(GREEN)Ready. Run: make device-check DEVICE=$(EMULATOR)$(NC)"

emulator-stop: ## Shut down the emulator
	-$(ADB) -s $(EMULATOR) emu kill
	@while $(ADB) devices | grep -q "^$(EMULATOR)"; do sleep 1; done

device-check: build ## Drive a debug copy on the phone against fake servers on this machine (CHECKS="check_keys ...")
ifeq ($(DEVICE),)
	$(error $(RED)No device found. Run 'make device' first.$(NC))
endif
	DEVICE=$(DEVICE) python3 -I tools/devicecheck/check.py $(CHECKS)

PARAKEET_DIR ?= /mnt/Wolf_1/_stacks/parakeet/data/models
BENCH_WAVS   ?= bench
FILES_DIR    := /sdcard/Android/data/$(PACKAGE)/files
DEBUG_FILES_DIR := /sdcard/Android/data/$(DEBUG_PACKAGE)/files

push-parakeet: ## Copy Parakeet model files to the phone (PARAKEET_DIR=...)
ifeq ($(DEVICE),)
	$(error $(RED)No device found. Run 'make device' first.$(NC))
endif
	$(ADB) -s $(DEVICE) shell mkdir -p $(FILES_DIR)/parakeet
	$(ADB) -s $(DEVICE) push $(PARAKEET_DIR)/nemo128.onnx $(PARAKEET_DIR)/encoder-model.int8.onnx \
		$(PARAKEET_DIR)/decoder_joint-model.int8.onnx $(PARAKEET_DIR)/vocab.txt $(FILES_DIR)/parakeet/
	@echo "$(GREEN)Pushed. Pick 'Local (Parakeet, experimental)' in Settings.$(NC)"

bench: ## Benchmark Parakeet vs Whisper on the phone with WAVs from BENCH_WAVS=dir
ifeq ($(DEVICE),)
	$(error $(RED)No device found. Run 'make device' first.$(NC))
endif
	@# External: gradlew connectedAndroidTest uninstalls the app afterwards, wiping its data
	$(GRADLEW) assembleDebug assembleDebugAndroidTest
	$(ADB) -s $(DEVICE) install -r $(APK)
	$(ADB) -s $(DEVICE) install -r -t $(TEST_APK)
	$(ADB) -s $(DEVICE) shell mkdir -p $(DEBUG_FILES_DIR)/bench
	$(ADB) -s $(DEVICE) shell rm -f $(DEBUG_FILES_DIR)/bench/results.txt
	$(ADB) -s $(DEVICE) push $(BENCH_WAVS)/*.wav $(DEBUG_FILES_DIR)/bench/
	$(ADB) -s $(DEVICE) shell am instrument -w -e class dev.starkbit.saki.backend.LocalEngineBenchmark \
		$(DEBUG_PACKAGE).test/androidx.test.runner.AndroidJUnitRunner
	@echo ""
	@$(ADB) -s $(DEVICE) shell cat $(DEBUG_FILES_DIR)/bench/results.txt
