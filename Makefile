APPLICATIONS := gateway core feature worker token
IMAGE_REGISTRY ?= registry.mra.local:8443/
IMAGE_PROJECT ?= mra-snapshot
IMAGE_TAG ?= $(shell git rev-parse --short HEAD)
HARBOR_ROBOT_USERNAME ?= robot_mra-snapshot+ci
HARBOR_ROBOT_SECRET ?= Robot-snapshot-1
export MRA_IMAGE_REGISTRY = $(IMAGE_REGISTRY)
export MRA_IMAGE_PROJECT = $(IMAGE_PROJECT)
export MRA_IMAGE_TAG = $(IMAGE_TAG)
PATH_SEPARATOR := $(if $(filter Windows_NT,$(OS)),;,:)
NX := $(if $(filter Windows_NT,$(OS)),nx.bat,./nx)

.PHONY: build-images push-images release-images registry-login deploy-applications bootstrap nx

deploy-keycloak-db:
	docker compose -f ./etc/docker/docker-compose.yaml up keycloak-db -d

deploy-keycloak:
	docker compose -f ./etc/docker/docker-compose.yaml up keycloak -d

deploy-rabbitmq:
	docker compose -f ./etc/docker/docker-compose.yaml up rabbitmq -d

deploy-blackbox:
	docker compose -f ./etc/docker/docker-compose.yaml up blackbox -d

deploy-prometheus:
	docker compose -f ./etc/docker/docker-compose.yaml up prometheus -d

deploy-tempo:
	docker compose -f ./etc/docker/docker-compose.yaml up tempo -d

deploy-grafana:
	docker compose -f ./etc/docker/docker-compose.yaml up grafana -d

deploy-elasticsearch:
	docker compose -f ./etc/docker/docker-compose.yaml up elasticsearch -d

deploy-kibana:
	docker compose -f ./etc/docker/docker-compose.yaml up kibana -d

deploy-elastic-agent:
	docker compose -f ./etc/docker/docker-compose.yaml up elastic-agent -d

deploy-traefik:
	docker compose -f ./etc/docker/docker-compose.yaml up traefik -d

deploy-traefik-experimental:
	docker compose -f ./etc/docker/docker-compose.yaml up traefik-experimental -d

deploy-redis-experimental:
	docker compose -f ./etc/docker/docker-compose.yaml up redis-experimental -d

deploy-mra-db:
	docker compose -f ./etc/docker/docker-compose.yaml up mra-db -d

deploy-harbor:
	docker compose -f ./etc/docker/docker-compose.yaml up harbor-setup -d

deploy-gitlab:
	docker compose -f ./etc/docker/docker-compose.yaml up gitlab-runner -d

deploy-sonarqube:
	docker compose -f ./etc/docker/docker-compose.yaml up sonarqube-setup -d

push-gitlab:
	-git remote add gitlab https://gitlab.mra.local:8443/demo/gs-microservices-reference-architecture.git
	git -c http.sslCAInfo=etc/certificate/root_ca.crt push -o ci.skip gitlab --all
	git -c http.sslCAInfo=etc/certificate/root_ca.crt push -o ci.skip gitlab --tags

start-ui:
	$(MAKE) -C apps/ui start

start-token-experimental:
	mvnw -pl apps/token -am -Dspring-boot.run.jvmArguments="-Dspring.profiles.active=local" spring-boot:run

start-gateway:
	mvnw -pl apps/gateway -am -Dspring-boot.run.jvmArguments="-Dspring.profiles.active=local" spring-boot:run

start-core:
	mvnw -pl apps/core -am -Dspring-boot.run.jvmArguments="-Dspring.profiles.active=local" spring-boot:run

start-feature:
	mvnw -pl apps/feature -am -Dspring-boot.run.jvmArguments="-Dspring.profiles.active=local" spring-boot:run

start-worker:
	mvnw -pl apps/worker -am -Dspring-boot.run.jvmArguments="-Dspring.profiles.active=local" spring-boot:run

nx-bootstrap:
	mvnw -B -q -N frontend:install-node-and-npm@nx-node

nx: export PATH := $(CURDIR)/target/node$(PATH_SEPARATOR)$(PATH)
nx:
	$(NX) $(ARGS)

# Maven instead of Nx: the Nx Maven batch runner ignores -D, so tests and Spotless could not be skipped (nrwl/nx#38231)
package-applications:
	mvnw -pl apps/gateway,apps/core,apps/feature,apps/worker,apps/token -am package -DskipTests -Dplugin.spotless.skip=true

# Maven instead of Nx: the Nx Maven batch runner ignores -D, so tests and Prettier could not be skipped (nrwl/nx#38231)
package-ui:
	mvnw -pl apps/ui -am package -DskipTests -Dplugin.prettier.skip=true

image-%:
	docker build \
	    -f etc/docker/java.Dockerfile \
		--build-arg MODULE=$* \
		--build-arg IMAGE_VERSION=$(IMAGE_TAG) \
		--build-arg IMAGE_REVISION=$(shell git rev-parse HEAD) \
		-t $(IMAGE_REGISTRY)$(IMAGE_PROJECT)/$*:$(IMAGE_TAG) \
		-t $(IMAGE_REGISTRY)$(IMAGE_PROJECT)/$*:latest \
		apps/$*

image-ui:
	docker build \
		-f etc/docker/nginx.Dockerfile \
		-t $(IMAGE_REGISTRY)$(IMAGE_PROJECT)/ui:$(IMAGE_TAG) \
		-t $(IMAGE_REGISTRY)$(IMAGE_PROJECT)/ui:latest \
		.

build-images: package-applications package-ui $(addprefix image-,$(APPLICATIONS)) image-ui

registry-login:
	echo $(HARBOR_ROBOT_SECRET)| docker login $(IMAGE_REGISTRY:/=) -u $(HARBOR_ROBOT_USERNAME) --password-stdin

push-%:
	docker push $(IMAGE_REGISTRY)$(IMAGE_PROJECT)/$*:$(IMAGE_TAG)
	docker push $(IMAGE_REGISTRY)$(IMAGE_PROJECT)/$*:latest

push-images: registry-login $(addprefix push-,$(APPLICATIONS)) push-ui

release-images: build-images
	$(MAKE) push-images

deploy-applications:
	docker compose -f ./etc/docker/docker-compose.yaml up gateway core feature worker ui --pull always -d

deploy-token-experimental:
	docker compose -f ./etc/docker/docker-compose.yaml up token-experimental --pull always -d

start-c4:
	docker compose -f ./etc/docker/docker-compose.yaml up likec4 -d

reset:
	docker compose -f ./etc/docker/docker-compose.yaml down -v
