# Doop Docker container #

## Build ##

To create a Docker container for Doop:

(1) Buid Doop using the "distribution" task:

```
./gradlew distZip
```

(2) Find the resulting archive, e.g.,
"build/distributions/doop-4.25.0.zip" and copy it to the Dockerfile
directory.

```
cp build/distributions/doop-4.25.0.zip docs/docker/
```

(3) Run, passing the base name of the archive (without the file
extension) as DOOP_VERSION; it defaults to the current version:

```
cd docs/docker
docker build --build-arg DOOP_VERSION=doop-4.25.0 -t doop-4.25.0 .
```

The image holds Java 21, Soufflé, the FlowLog compiler with a Rust
toolchain, and the JRE platform libraries of doop-benchmarks; their
versions are build arguments too (SOUFFLE_VERSION, FLOWLOG_VERSION,
RUST_VERSION). Building Soufflé from source takes a while.

(4) Create a local directory for Doop's cache/out directories (needed
since analysis data may not fit the default Docker filesystem size
limit):

```
mkdir doop-data
```

## Use ##

Create the container, passing the doop-data directory as "data" inside
the container (if `realpath` is not available, replace with absolute
path of doop-data):

```
docker container create --name doop_container -v $(realpath ./doop-data):/data -t doop-4.25.0
```

Start the container:
```
docker start doop_container
```

To connect to the container via shell:

```
docker exec -it doop_container /bin/bash
```

To run an analysis inside the container and check its output
relations:

```
root@af6ca7193b3d:/# cd $DOOP_HOME
root@af6ca7193b3d:/doop/doop-4.25.0# bin/doop -i /path/to/app.jar -a context-insensitive --id test
root@af6ca7193b3d:/doop/doop-4.25.0# ls /data/out/test/database/
```

To run the same analysis on the FlowLog engine (see `docs/flowlog.md`),
pass the compiler directory, which the image provides as FLOWLOG_HOME:

```
root@af6ca7193b3d:/doop/doop-4.25.0# bin/doop -i /path/to/app.jar -a context-insensitive --id test-flowlog --Xvia-flowlog $FLOWLOG_HOME
```

The first FlowLog run compiles the analysis to a native executable and
builds its Rust dependencies, which takes several minutes; the results
are kept under `/data/cache/flowlog-analyses`, so they survive the
container as long as the data directory does.

## Publishing in Docker Hub ##

The following commands publish the Doop image to the [gfour/doop repository](https://hub.docker.com/r/gfour/doop) in Docker Hub:

```
docker tag doop-4.25.0 gfour/doop:4.25.0
docker push gfour/doop:4.25.0
```

## Notes ##

* This container does not contain the old Datalog engine used for
  legacy logic (pa-datalog).

* Only the `JREs` directory of doop-benchmarks is in the image (a sparse
  checkout); mount the benchmarks you want to analyze.

* The development environment inside the container is minimal: only
  busybox/nano are installed by default.

* For old builds of Doop (with dynamic "+" dependencies in Gradle),
  the Gradle build scripts may have to be edited prior to "distZip"
  for reproducibility.
